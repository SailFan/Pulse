package com.pulse.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.ApiDefinition;
import com.pulse.dto.ApiTestingDtos.PerfGenerateRequest;
import com.pulse.dto.ApiTestingDtos.PerfGenerateResponse;
import com.pulse.dto.PlanDtos.CreatePlanRequest;
import com.pulse.dto.ScriptDtos.CreateScriptRequest;
import com.pulse.repository.ApiDefinitionRepository;
import com.pulse.repository.EnvironmentRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 由接口定义确定性生成 Gatling 脚本，并自动创建「性能场景」（Plan）。
 * 脚本中的 baseUrl / 压力模型 / 协议配置继续用平台占位符，由 injector 在执行时注入。
 */
@Service
@RequiredArgsConstructor
public class PerfScenarioService {

    private final ApiDefinitionRepository definitionRepository;
    private final EnvironmentRepository environmentRepository;
    private final ScriptService scriptService;
    private final PlanService planService;
    private final ObjectMapper objectMapper;

    private static final Pattern VAR = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.-]+)\\s*}}");

    public PerfGenerateResponse generate(String apiId, PerfGenerateRequest req) {
        ApiDefinition api = definitionRepository.findById(apiId)
                .orElseThrow(() -> ApiException.notFound("接口不存在: " + apiId));
        if (req.environmentId() == null || req.environmentId().isBlank()) {
            throw ApiException.badRequest("请选择执行环境");
        }
        environmentRepository.findById(req.environmentId())
                .orElseThrow(() -> ApiException.badRequest("环境不存在: " + req.environmentId()));
        String method = api.getMethod() == null ? "GET" : api.getMethod().toUpperCase();
        if (!List.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(method)) {
            throw ApiException.badRequest("暂不支持为 " + method + " 方法生成性能脚本，请手动编写");
        }

        List<String> warnings = new ArrayList<>();
        String className = className(api);
        String script = render(api, method, className, req.targetP95(), req.targetErrorRate(), warnings);

        String displayName = req.name() == null || req.name().isBlank()
                ? "性能-" + api.getName() : req.name().trim();
        var scriptResp = scriptService.create(new CreateScriptRequest(
                displayName,
                "由接口「" + api.getName() + "」（" + method + " " + api.getPath() + "）自动生成",
                "SCALA",
                script));
        var planResp = planService.create(new CreatePlanRequest(
                displayName,
                "由接口「" + api.getName() + "」自动生成，源接口 id=" + api.getId(),
                scriptResp.id(),
                req.environmentId(),
                req.targetP95(),
                req.targetErrorRate(),
                null,
                null,
                req.testDataId()));
        return new PerfGenerateResponse(scriptResp.id(), planResp.id(), className, script, warnings);
    }

    private String render(ApiDefinition api, String method, String className,
                          Double targetP95, Double targetErrorRate, List<String> warnings) {
        String path = substituteVars(api.getPath());
        String httpName = escape(method + " " + api.getPath());
        String scenarioName = escape(api.getName() == null ? "generated" : api.getName());

        boolean hasVariables = VAR.matcher(nullSafe(api.getPath())).find()
                || VAR.matcher(nullSafe(api.getBody())).find()
                || VAR.matcher(nullSafe(api.getQueryParams())).find()
                || VAR.matcher(nullSafe(api.getHeaders())).find();

        StringBuilder sb = new StringBuilder();
        sb.append("import io.gatling.core.Predef._\n");
        sb.append("import io.gatling.http.Predef._\n");
        sb.append("import scala.concurrent.duration._\n\n");
        sb.append("class ").append(className).append(" extends Simulation {\n\n");
        sb.append("  val httpProtocol = http\n");
        sb.append("    .baseUrl(\"__BASE_URL__\")\n");
        sb.append("    .acceptHeader(\"application/json\")\n");
        sb.append("    __PROTOCOL_CONFIG__\n\n");
        sb.append("  // 平台按计划绑定的测试数据注入 feeder；未绑定为空 feeder\n");
        sb.append("  val feeder = __FEEDER__\n\n");
        sb.append("  val scn = scenario(\"").append(scenarioName).append("\")\n");
        sb.append("    .feed(feeder)\n");
        sb.append("    .exec(\n");
        sb.append("      http(\"").append(httpName).append("\")\n");
        sb.append("        .").append(method.toLowerCase()).append("(\"").append(path).append("\")\n");

        for (Map.Entry<String, String> e : parseJsonObject(api.getHeaders()).entrySet()) {
            sb.append("        .header(\"").append(escape(e.getKey())).append("\", \"")
                    .append(escape(substituteVars(e.getValue()))).append("\")\n");
        }
        for (Map.Entry<String, String> e : parseJsonObject(api.getQueryParams()).entrySet()) {
            sb.append("        .queryParam(\"").append(escape(e.getKey())).append("\", \"")
                    .append(escape(substituteVars(e.getValue()))).append("\")\n");
        }
        if (api.getBody() != null && !api.getBody().isBlank() && !"GET".equals(method)) {
            sb.append("        .body(StringBody(").append(scalaString(substituteVars(api.getBody())))
                    .append("))\n");
        }
        sb.append("        .check(status.in(200 to 299))\n");
        appendExtractorChecks(sb, api, warnings);
        sb.append("    )\n\n");
        sb.append("  setUp(\n");
        sb.append("    scn.inject(__INJECTION__).protocols(httpProtocol)\n");
        sb.append("  )");
        List<String> assertions = assertions(targetP95, targetErrorRate);
        if (!assertions.isEmpty()) {
            sb.append(".assertions(\n");
            for (int i = 0; i < assertions.size(); i++) {
                sb.append("    ").append(assertions.get(i));
                sb.append(i < assertions.size() - 1 ? ",\n" : "\n");
            }
            sb.append("  )");
        }
        sb.append("\n}\n");

        if (hasVariables) {
            warnings.add("接口中使用了 {{变量}}，已转换为 ${变量}；请确认性能场景已绑定测试数据，否则变量取不到值");
        }
        if (api.getPreRequestScript() != null && !api.getPreRequestScript().isBlank()) {
            warnings.add("接口含前置脚本，暂不支持自动转换为 Gatling，已忽略");
        }
        return sb.toString();
    }

    private void appendExtractorChecks(StringBuilder sb, ApiDefinition api, List<String> warnings) {
        if (api.getResponseExtractors() == null || api.getResponseExtractors().isBlank()) {
            return;
        }
        List<Map<String, Object>> configs;
        try {
            configs = objectMapper.readValue(api.getResponseExtractors(),
                    new TypeReference<List<Map<String, Object>>>() {
                    });
        } catch (Exception e) {
            warnings.add("响应提取配置不是合法 JSON，已跳过");
            return;
        }
        for (Map<String, Object> cfg : configs) {
            String variable = str(cfg.get("variable"));
            String source = str(cfg.get("source")).toUpperCase();
            String expression = str(cfg.get("expression"));
            if (variable == null || variable.isBlank()) {
                continue;
            }
            String check = switch (source) {
                case "JSON" -> "jsonPath(\"$." + escape(jsonExpr(expression)) + "\")";
                case "HEADER" -> "header(\"" + escape(expression) + "\")";
                case "REGEX" -> "regex(\"" + escape(expression) + "\")";
                default -> null;
            };
            if (check == null) {
                warnings.add("提取变量 " + variable + " 的来源 " + source + " 暂不支持生成 Gatling check，已跳过");
                continue;
            }
            sb.append("        .check(").append(check)
                    .append(".saveAs(\"").append(escape(variable)).append("\"))\n");
        }
    }

    private List<String> assertions(Double p95, Double errorRate) {
        List<String> list = new ArrayList<>();
        if (p95 != null && p95 > 0) {
            list.add("global.responseTime.percentile3.lt(" + Math.round(p95) + ")");
        }
        if (errorRate != null && errorRate > 0) {
            list.add("global.failedRequests.percent.lte("
                    + String.format(java.util.Locale.ROOT, "%.2f", errorRate * 100) + ")");
        }
        return list;
    }

    private static String className(ApiDefinition api) {
        String base = api.getName() == null ? "" : api.getName().replaceAll("[^A-Za-z0-9]", "");
        if (base.isBlank()) {
            base = "Generated" + System.currentTimeMillis() % 100000;
        }
        if (Character.isDigit(base.charAt(0))) {
            base = "Api" + base;
        }
        return "Perf" + base;
    }

    private Map<String, String> parseJsonObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null || json.isBlank()) {
            return map;
        }
        try {
            var node = objectMapper.readTree(json);
            if (node.isObject()) {
                node.fields().forEachRemaining(e -> map.put(e.getKey(), e.getValue().asText()));
            }
        } catch (Exception ignored) {
            // 非法 JSON 忽略
        }
        return map;
    }

    private static String substituteVars(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        Matcher m = VAR.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement("${" + m.group(1) + "}"));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String jsonExpr(String expression) {
        if (expression == null) {
            return "";
        }
        String e = expression.trim();
        if (e.startsWith("$.")) {
            return e.substring(2);
        }
        if (e.startsWith("$")) {
            return e.substring(1);
        }
        return e;
    }

    /** Scala 字符串转义（用于普通双引号字符串）。 */
    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    /** 生成 Scala 字符串字面量：优先三引号，包含三引号时退化为转义字符串。 */
    private static String scalaString(String text) {
        if (text == null) {
            return "\"\"";
        }
        if (!text.contains("\"\"\"")) {
            return "\"\"\"" + text + "\"\"\"";
        }
        return "\"" + escape(text) + "\"";
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
