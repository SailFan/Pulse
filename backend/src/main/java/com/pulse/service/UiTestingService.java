package com.pulse.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.Environment;
import com.pulse.domain.UiCase;
import com.pulse.domain.UiRun;
import com.pulse.domain.UiRunner;
import com.pulse.dto.UiTestingDtos.CiPayload;
import com.pulse.dto.UiTestingDtos.UiCaseRequest;
import com.pulse.dto.UiTestingDtos.UiCaseResponse;
import com.pulse.dto.UiTestingDtos.UiDebugResponse;
import com.pulse.dto.UiTestingDtos.UiRunCallbackRequest;
import com.pulse.dto.UiTestingDtos.UiRunResponse;
import com.pulse.repository.EnvironmentRepository;
import com.pulse.repository.UiCaseRepository;
import com.pulse.repository.UiRunRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UI 测试：用例编排 + 两种执行方式。
 * <ul>
 *   <li>CI：平台触发外部流水线（Webhook），CI 执行后回调；</li>
 *   <li>RUNNER：平台把用例下发给独立 UI Runner（Playwright），轮询执行结果与截图。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class UiTestingService {

    private static final Set<String> RUN_STATUS = Set.of("PENDING", "TRIGGERED", "RUNNING", "SUCCESS", "FAILED");
    private static final Pattern VAR_PATTERN = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.-]+)\\s*}}");

    private final UiCaseRepository caseRepository;
    private final UiRunRepository runRepository;
    private final EnvironmentRepository environmentRepository;
    private final UiRunnerService runnerService;
    private final DebugBrowserService debugBrowserService;
    private final ObjectMapper objectMapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public List<UiCaseResponse> list() {
        return caseRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public UiCaseResponse get(String id) {
        return toResponse(findCase(id));
    }

    @Transactional
    public UiCaseResponse create(UiCaseRequest req) {
        Instant now = Instant.now();
        UiCase c = UiCase.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .browser(normalizeBrowser(req.browser()))
                .steps(req.steps())
                .ciWebhook(req.ciWebhook())
                .ciToken(req.ciToken())
                .executorType(normalizeExecutor(req.executorType()))
                .runnerId(req.runnerId())
                .variables(req.variables())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toResponse(caseRepository.save(c));
    }

    @Transactional
    public UiCaseResponse update(String id, UiCaseRequest req) {
        UiCase c = findCase(id);
        c.setName(req.name());
        c.setDescription(req.description());
        c.setBrowser(normalizeBrowser(req.browser()));
        c.setSteps(req.steps());
        c.setCiWebhook(req.ciWebhook());
        if (req.ciToken() != null) {
            c.setCiToken(req.ciToken().isBlank() ? null : req.ciToken());
        }
        c.setExecutorType(normalizeExecutor(req.executorType()));
        c.setRunnerId(req.runnerId());
        c.setVariables(req.variables());
        c.setUpdatedAt(Instant.now());
        return toResponse(caseRepository.save(c));
    }

    @Transactional
    public void delete(String id) {
        findCase(id);
        caseRepository.deleteById(id);
    }

    /** 触发一次执行：RUNNER 下发给独立 Runner；CI 走 Webhook。 */
    @Transactional
    public UiRunResponse trigger(String caseId, String triggerType, String environmentId, String runnerIdOverride) {
        UiCase c = findCase(caseId);
        String baseUrl = null;
        if (environmentId != null && !environmentId.isBlank()) {
            Environment env = environmentRepository.findById(environmentId).orElse(null);
            baseUrl = env == null ? null : env.getBaseUrl();
        }
        Instant now = Instant.now();
        UiRun run = runRepository.save(UiRun.builder()
                .id(UUID.randomUUID().toString())
                .caseId(c.getId())
                .caseName(c.getName())
                .status("PENDING")
                .triggerType(triggerType == null || triggerType.isBlank() ? "MANUAL" : triggerType)
                .createdAt(now)
                .updatedAt(now)
                .build());

        if ("RUNNER".equals(c.getExecutorType())) {
            return triggerRunner(c, run, baseUrl, runnerIdOverride);
        }
        return triggerCi(c, run);
    }

    private UiRunResponse triggerRunner(UiCase c, UiRun run, String baseUrl, String runnerIdOverride) {
        UiRunner runner;
        try {
            String preferred = runnerIdOverride != null && !runnerIdOverride.isBlank()
                    ? runnerIdOverride : c.getRunnerId();
            runner = runnerService.resolve(preferred, null);
        } catch (Exception e) {
            run.setStatus("FAILED");
            run.setMessage(e.getMessage());
            return toRun(runRepository.save(run));
        }
        if (runner == null) {
            run.setStatus("FAILED");
            run.setMessage("没有在线的 UI Runner，请到「公共资源 → UI Runner 管理」注册或检查心跳");
            return toRun(runRepository.save(run));
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("runId", run.getId());
            payload.put("caseId", c.getId());
            payload.put("caseName", c.getName());
            payload.put("browser", c.getBrowser());
            payload.put("steps", c.getSteps());
            payload.put("variables", c.getVariables());
            payload.put("baseUrl", baseUrl);
            HttpRequest request = HttpRequest.newBuilder(URI.create(runner.getBaseUrl() + "/api/run"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = http.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                run.setStatus("FAILED");
                run.setMessage("Runner 受理失败：HTTP " + resp.statusCode());
                return toRun(runRepository.save(run));
            }
            Map<String, Object> body = objectMapper.readValue(resp.body(),
                    new TypeReference<Map<String, Object>>() {
                    });
            Object runnerRunId = body.get("runId");
            run.setRunnerId(runner.getId());
            run.setRunnerRunId(runnerRunId == null ? null : String.valueOf(runnerRunId));
            run.setStatus("TRIGGERED");
            run.setMessage("已提交到 UI Runner「" + runner.getName() + "」，等待执行");
        } catch (Exception e) {
            run.setStatus("FAILED");
            run.setMessage("Runner 触发失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        run.setUpdatedAt(Instant.now());
        return toRun(runRepository.save(run));
    }

    private UiRunResponse triggerCi(UiCase c, UiRun run) {
        if (c.getCiWebhook() == null || c.getCiWebhook().isBlank()) {
            run.setMessage("未配置 CI Webhook：请在 CI 中执行该用例，并回调 /api/ui-runs/" + run.getId() + "/callback");
            return toRun(runRepository.save(run));
        }
        try {
            CiPayload payload = new CiPayload(run.getId(), c.getId(), c.getName(), c.getBrowser(),
                    c.getSteps(), null, List.of("pulse-ui"));
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(c.getCiWebhook()))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8));
            if (c.getCiToken() != null && !c.getCiToken().isBlank()) {
                b.header("Authorization", "Bearer " + c.getCiToken().trim());
            }
            HttpResponse<String> resp = http.send(b.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            boolean ok = resp.statusCode() >= 200 && resp.statusCode() < 300;
            run.setStatus(ok ? "TRIGGERED" : "FAILED");
            run.setMessage(ok
                    ? "已触发 CI（HTTP " + resp.statusCode() + "），等待回调"
                    : "CI 触发失败：HTTP " + resp.statusCode());
        } catch (Exception e) {
            run.setStatus("FAILED");
            run.setMessage("CI 触发失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        run.setUpdatedAt(Instant.now());
        return toRun(runRepository.save(run));
    }

    /** 每 5 秒轮询一次 Runner 执行状态，回写步骤结果与附件。 */
    @Scheduled(fixedDelay = 5_000, initialDelay = 5_000)
    public void pollRunnerRuns() {
        List<UiRun> pending = runRepository.findByRunnerRunIdIsNotNullAndStatusIn(
                List.of("TRIGGERED", "RUNNING"));
        for (UiRun run : pending) {
            try {
                String baseUrl = runnerService.baseUrlOf(run.getRunnerId());
                if (baseUrl == null) {
                    run.setStatus("FAILED");
                    run.setMessage("UI Runner 已被删除");
                    run.setUpdatedAt(Instant.now());
                    runRepository.save(run);
                    continue;
                }
                HttpRequest request = HttpRequest.newBuilder(
                                URI.create(baseUrl + "/api/run/" + run.getRunnerRunId()))
                        .timeout(Duration.ofSeconds(10)).GET().build();
                HttpResponse<String> resp = http.send(request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (resp.statusCode() == 404) {
                    run.setStatus("FAILED");
                    run.setMessage("Runner 中不存在该运行记录（可能已重启）");
                    run.setUpdatedAt(Instant.now());
                    runRepository.save(run);
                    continue;
                }
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    continue;
                }
                Map<String, Object> body = objectMapper.readValue(resp.body(),
                        new TypeReference<Map<String, Object>>() {
                        });
                String status = String.valueOf(body.get("status"));
                if (List.of("SUCCESS", "FAILED", "RUNNING").contains(status)) {
                    run.setStatus(status);
                }
                if (body.get("message") != null) {
                    run.setMessage(String.valueOf(body.get("message")));
                }
                if (body.get("steps") != null) {
                    run.setStepsJson(objectMapper.writeValueAsString(body.get("steps")));
                }
                if (body.get("artifacts") != null) {
                    run.setArtifactsJson(objectMapper.writeValueAsString(body.get("artifacts")));
                }
                run.setUpdatedAt(Instant.now());
                runRepository.save(run);
            } catch (Exception ignored) {
                // 网络抖动，下一轮再试
            }
        }
    }

    /** 编辑时试运行：优先内置浏览器；不可用时降级为静态检查（都不需要 Runner）。 */
    public UiDebugResponse debug(String browser, String steps, String variables, String baseUrl, String runnerId) {
        if (steps == null || steps.isBlank()) {
            throw ApiException.badRequest("没有可执行的步骤");
        }
        if (debugBrowserService.isEnabled()) {
            try {
                return debugBrowserService.run(browser, steps, variables, baseUrl);
            } catch (Exception e) {
                return staticCheck(steps, variables, "内置浏览器不可用：" + (e.getMessage() == null
                        ? e.getClass().getSimpleName() : e.getMessage()));
            }
        }
        return staticCheck(steps, variables, null);
    }

    /** 无浏览器时的静态检查：动作、必填字段、变量是否定义。 */
    private UiDebugResponse staticCheck(String stepsJson, String variablesJson, String note) {
        List<Map<String, Object>> steps;
        try {
            steps = objectMapper.readValue(stepsJson, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            return new UiDebugResponse("STATIC", "FAILED", "步骤 JSON 不合法", List.of());
        }
        if (steps == null || steps.isEmpty()) {
            return new UiDebugResponse("STATIC", "FAILED", "没有可执行的步骤", List.of());
        }
        Map<String, String> vars = new LinkedHashMap<>();
        if (variablesJson != null && !variablesJson.isBlank()) {
            try {
                Map<String, Object> raw = objectMapper.readValue(variablesJson,
                        new TypeReference<Map<String, Object>>() {
                        });
                raw.forEach((k, v) -> vars.put(k, v == null ? "" : String.valueOf(v)));
            } catch (Exception ignored) {
                // 变量非法时按空处理
            }
        }
        List<Map<String, Object>> results = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            Map<String, Object> step = steps.get(i);
            String action = str(step.get("action"), "").toLowerCase();
            String selector = substituteVars(str(step.get("selector"), ""), vars);
            String value = substituteVars(str(step.get("value"), ""), vars);
            String error = null;
            if (action.equals("goto") && selector.isBlank()) {
                error = "请填写页面路径";
            } else if (List.of("click", "fill", "select", "asserttext", "assertvisible", "upload").contains(action)
                    && selector.isBlank()) {
                error = "请填写选择器";
            } else if (action.equals("asserttext") && value.isBlank()) {
                error = "请填写预期文本";
            } else if (action.equals("upload") && value.isBlank()) {
                error = "请填写文件路径";
            } else if (action.equals("js") && value.isBlank()) {
                error = "请填写 JS 代码";
            }
            if (error == null) {
                error = undefinedVariables(str(step.get("selector"), ""), vars);
            }
            if (error == null) {
                error = undefinedVariables(str(step.get("value"), ""), vars);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("seq", i + 1);
            result.put("action", action);
            result.put("selector", selector);
            result.put("value", value);
            result.put("status", error == null ? "SUCCESS" : "FAILED");
            result.put("durationMs", 0);
            if (error != null) {
                result.put("error", error);
                errors.add("第 " + (i + 1) + " 步：" + error);
            }
            results.add(result);
        }
        String status = errors.isEmpty() ? "SUCCESS" : "FAILED";
        String message = errors.isEmpty() ? "静态检查通过（未执行浏览器）" : String.join("；", errors);
        if (note != null) {
            message = note + "；" + message;
        }
        return new UiDebugResponse("STATIC", status, message, results);
    }

    private static String undefinedVariables(String text, Map<String, String> vars) {
        Matcher m = VAR_PATTERN.matcher(text == null ? "" : text);
        while (m.find()) {
            if (!vars.containsKey(m.group(1))) {
                return "变量 " + m.group(1) + " 未定义";
            }
        }
        return null;
    }

    private static String substituteVars(String text, Map<String, String> vars) {
        if (text == null || text.isEmpty() || vars.isEmpty()) {
            return text;
        }
        Matcher m = VAR_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(vars.getOrDefault(m.group(1), m.group(0))));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String str(Object value, String defaultValue) {
        return value == null ? defaultValue : String.valueOf(value);
    }

    /** CI 回调：上报最终结果。 */
    @Transactional
    public UiRunResponse callback(String runId, UiRunCallbackRequest req) {
        UiRun run = runRepository.findById(runId)
                .orElseThrow(() -> ApiException.notFound("UI 运行记录不存在: " + runId));
        String status = req.status() == null ? "" : req.status().trim().toUpperCase();
        if (!RUN_STATUS.contains(status) || "PENDING".equals(status) || "TRIGGERED".equals(status)) {
            throw ApiException.badRequest("回调状态只能是 SUCCESS 或 FAILED");
        }
        run.setStatus(status);
        run.setMessage(req.message());
        run.setUpdatedAt(Instant.now());
        return toRun(runRepository.save(run));
    }

    public List<UiRunResponse> listRuns(String caseId) {
        List<UiRun> runs = (caseId == null || caseId.isBlank())
                ? runRepository.findTop50ByOrderByCreatedAtDesc()
                : runRepository.findTop50ByCaseIdOrderByCreatedAtDesc(caseId);
        return runs.stream().map(this::toRun).toList();
    }

    private UiCase findCase(String id) {
        return caseRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("UI 用例不存在: " + id));
    }

    private static String normalizeBrowser(String browser) {
        return browser == null || browser.isBlank() ? "chrome" : browser.trim().toLowerCase();
    }

    private static String normalizeExecutor(String executor) {
        return "RUNNER".equalsIgnoreCase(executor == null ? "" : executor.trim()) ? "RUNNER" : "CI";
    }

    private UiCaseResponse toResponse(UiCase c) {
        return new UiCaseResponse(c.getId(), c.getName(), c.getDescription(), c.getBrowser(),
                c.getSteps(), stepCount(c.getSteps()), c.getCiWebhook(),
                c.getCiWebhook() != null && !c.getCiWebhook().isBlank(),
                c.getExecutorType() == null ? "CI" : c.getExecutorType(),
                c.getRunnerId(), c.getVariables(),
                c.getCreatedAt(), c.getUpdatedAt());
    }

    private int stepCount(String steps) {
        if (steps == null || steps.isBlank()) {
            return 0;
        }
        try {
            var node = objectMapper.readTree(steps);
            return node.isArray() ? node.size() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private UiRunResponse toRun(UiRun r) {
        return new UiRunResponse(r.getId(), r.getCaseId(), r.getCaseName(), r.getStatus(),
                r.getTriggerType(), r.getMessage(), r.getRunnerId(),
                parseList(r.getStepsJson()), parseList(r.getArtifactsJson()),
                r.getCreatedAt(), r.getUpdatedAt());
    }

    private List<Map<String, Object>> parseList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }
}
