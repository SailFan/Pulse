package com.pulse.injector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.injector.dto.RunDtos.ErrorDetail;
import com.pulse.injector.dto.RunDtos.ErrorTimePoint;
import com.pulse.injector.dto.RunDtos.InjectorMetricPoint;
import com.pulse.injector.dto.RunDtos.RunReport;
import com.pulse.injector.dto.RunDtos.RunRequest;
import com.pulse.injector.dto.RunDtos.RunStatus;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 执行管理：将上传脚本写入临时 Maven 工程，调用 {@code mvn gatling:test} 执行，
 * 解析 {@code global_stats.json} 得到结构化指标，读取原生报告 HTML。
 *
 * <p>阶段二实现。关键点：
 * <ul>
 *   <li>占位符注入：脚本中 {@code __BASE_URL__} / {@code __CONCURRENCY__} 等由平台参数替换，
 *       脚本内不出现真实地址（PRD 5.2）。</li>
 *   <li>指标来自 Gatling 的 {@code global_stats.json}，避免解析 HTML（PRD 5.2）。</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class RunManager {

    private static final Pattern CLASS_PATTERN =
            Pattern.compile("class\\s+(\\w+)\\s+extends\\s+Simulation");
    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("package\\s+([\\w.]+)");

    private final ObjectMapper objectMapper;

    @Value("${pulse.injector.work-dir:./runs}")
    private String workDir;

    @Value("${pulse.injector.mvn:mvn}")
    private String mvnExec;

    private final Map<String, RunHandle> runs = new ConcurrentHashMap<>();

    public RunStatus start(RunRequest req) {
        String runId = UUID.randomUUID().toString();
        RunHandle handle = new RunHandle();
        handle.status = "RUNNING";
        handle.durationSeconds = Math.max(1, req.durationSeconds());
        runs.put(runId, handle);

        Thread t = new Thread(() -> execute(runId, req, handle), "run-" + runId);
        t.setDaemon(true);
        t.start();
        return new RunStatus(runId, handle.status, handle.log.toString(), handle.failureReason);
    }

    public RunStatus status(String runId) {
        RunHandle h = runs.get(runId);
        if (h == null) {
            return new RunStatus(runId, "FAILED", "", "未知 runId: " + runId);
        }
        return new RunStatus(runId, h.status, drainLog(h), h.failureReason);
    }

    public void stop(String runId) {
        RunHandle h = runs.get(runId);
        if (h != null && h.process != null) {
            h.process.destroy();
            h.status = "CANCELED";
            h.failureReason = "手动取消";
        }
    }

    public RunReport report(String runId) {
        RunHandle h = runs.get(runId);
        if (h == null || h.metrics == null) {
            throw new IllegalStateException("报告不可用");
        }
        return h.metrics;
    }

    private void execute(String runId, RunRequest req, RunHandle h) {
        Path runDir = Path.of(workDir, runId);
        try {
            Files.createDirectories(runDir.resolve("src/test/scala"));
            copyTemplate(runDir);
            writeGatlingConf(runDir, req);

            String dataFile = writeTestData(runDir, req);
            String script = injectPlaceholders(req, dataFile);
            String fqcn = writeScript(runDir, script);

            h.log.append("开始执行: mvn gatling:test -Dgatling.simulationClass=").append(fqcn).append('\n');
            List<String> cmd = new ArrayList<>();
            if (isWindows()) {
                // Windows 上 mvn 是 mvn.cmd，需经 cmd /c 才能被找到
                cmd.add("cmd");
                cmd.add("/c");
            }
            cmd.add(mvnExec);
            cmd.add("-q");
            cmd.add("-f");
            cmd.add(runDir.resolve("pom.xml").toString());
            cmd.add("gatling:test");
            cmd.add("-Dgatling.simulationClass=" + fqcn);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            h.process = pb.start();

            // 采集 injector 自身资源（判断压测机是否先到瓶颈）
            InjectorMetricsCollector metricCollector = new InjectorMetricsCollector();
            AtomicBoolean collecting = new AtomicBoolean(true);
            Thread metricThread = new Thread(() -> {
                int seq = 0;
                long start = System.currentTimeMillis();
                while (collecting.get()) {
                    try {
                        h.injectorMetrics.add(metricCollector.sample(seq));
                    } catch (Exception ignored) {
                        // 单次采样失败不中断
                    }
                    sleepQuietly(5000);
                    seq = (int) ((System.currentTimeMillis() - start) / 1000);
                }
            }, "injector-metrics-" + runId);
            metricThread.setDaemon(true);
            metricThread.start();

            try (var reader = h.process.inputReader(StandardCharsets.UTF_8)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    h.log.append(line).append('\n');
                }
            }
            int exit = h.process.waitFor();
            h.process = null;
            collecting.set(false);
            try {
                metricThread.join(2000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            if ("CANCELED".equals(h.status)) {
                return;
            }
            if (exit != 0) {
                h.status = "FAILED";
                h.failureReason = "编译/执行失败，exit=" + exit;
                return;
            }
            h.metrics = collect(runId, runDir, h.durationSeconds, h.injectorMetrics);
            h.status = "SUCCESS";
        } catch (Exception e) {
            h.status = "FAILED";
            h.failureReason = e.getMessage();
        }
    }

    private void copyTemplate(Path runDir) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/gatling-template/pom.xml")) {
            if (in == null) {
                throw new IOException("缺少资源 gatling-template/pom.xml");
            }
            Files.copy(in, runDir.resolve("pom.xml"), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private String injectPlaceholders(RunRequest req, String dataFile) {
        return req.scriptContent()
                .replace("__BASE_URL__", req.baseUrl())
                .replace("__INJECTION__", buildInjection(req))
                .replace("__PROTOCOL_CONFIG__", buildProtocolConfig(req))
                .replace("__DATA_FILE__", dataFile == null ? "" : dataFile)
                // 整段 feeder 声明：绑定数据 -> csv("data.csv").circular；未绑定 -> 空迭代器（feed 为空操作）
                .replace("__FEEDER__", feederExpr(dataFile, req.feederStrategy()))
                // 兼容旧模板占位符
                .replace("__CONCURRENCY__", String.valueOf(req.concurrency()))
                .replace("__RAMP_SECONDS__", String.valueOf(req.rampSeconds()))
                .replace("__DURATION_SECONDS__", String.valueOf(req.durationSeconds()));
    }

    /** 生成脚本中 {@code val feeder = __FEEDER__} 的表达式。 */
    private static String feederExpr(String dataFile, String strategy) {
        if (dataFile == null || dataFile.isBlank()) {
            // 未绑定数据：用永不耗尽的空 Map 迭代器，feed 动作为空操作（Gatling 不允许 feed 空迭代器）
            return "Iterator.continually(Map.empty[String, Any])";
        }
        String fn = dataFile.toLowerCase().endsWith(".json") ? "jsonFile" : "csv";
        return fn + "(\"" + dataFile + "\")." + normalizeStrategy(strategy);
    }

    private static String normalizeStrategy(String strategy) {
        if (strategy == null || strategy.isBlank()) {
            return "circular";
        }
        String s = strategy.trim().toLowerCase();
        return switch (s) {
            case "queue", "circular", "random", "shuffle" -> s;
            default -> "circular";
        };
    }

    /** 将测试数据写入临时工程的 resources 目录，返回文件名（供脚本 csv("...") 引用）。 */
    private String writeTestData(Path runDir, RunRequest req) {
        if (req.testDataContent() == null || req.testDataContent().isBlank()) {
            return null;
        }
        String format = req.testDataFormat() == null ? "CSV" : req.testDataFormat().toUpperCase();
        String filename = switch (format) {
            case "JSON" -> "data.json";
            case "TEXT" -> "data.txt";
            default -> "data.csv";
        };
        try {
            Path resources = runDir.resolve("src/test/resources");
            Files.createDirectories(resources);
            Files.writeString(resources.resolve(filename), req.testDataContent(), StandardCharsets.UTF_8);
            return filename;
        } catch (IOException e) {
            return null;
        }
    }

    /** 按压力模型生成 Gatling 注入表达式（loadModel 映射到不同注入 API）。 */
    private String buildInjection(RunRequest req) {
        switch (normalizeModel(req.loadModel())) {
            case "RPS": {
                int rps = req.targetRps() == null ? req.concurrency() : req.targetRps();
                int dur = Math.max(1, req.durationSeconds());
                return String.format("constantUsersPerSec(%d).during(%d)", rps, dur);
            }
            case "STEPS": {
                int start = req.concurrency();
                int stepUsers = req.stepUsers() == null ? start : req.stepUsers();
                int stepDur = req.stepDurationSeconds() == null ? 10 : Math.max(1, req.stepDurationSeconds());
                int stepCount = Math.max(1, req.durationSeconds() / stepDur);
                int ramp = Math.max(0, req.rampSeconds());
                String head = ramp > 0
                        ? String.format("rampConcurrentUsers(%d).during(%d)", start, ramp)
                        : String.format("atOnceUsers(%d)", start);
                return head + String.format(", incrementConcurrentUsers(%d).times(%d).eachLevelLasting(%d)",
                        stepUsers, stepCount, stepDur);
            }
            default: { // CONCURRENT
                int ramp = Math.max(0, req.rampSeconds());
                return String.format("rampUsers(%d).during(%d)", req.concurrency(), ramp);
            }
        }
    }

    /** 生成额外的 http 协议配置：自定义请求头。超时走 gatling.conf（Gatling 3.10 的 HttpProtocolBuilder 无超时 DSL）。 */
    private String buildProtocolConfig(RunRequest req) {
        StringBuilder sb = new StringBuilder();
        if (req.headers() != null && !req.headers().isBlank()) {
            try {
                JsonNode node = objectMapper.readTree(req.headers());
                if (node.isObject()) {
                    node.fields().forEachRemaining(e ->
                            sb.append(".header(").append(quote(e.getKey())).append(", ")
                                    .append(quote(e.getValue().asText())).append(")"));
                }
            } catch (IOException e) {
                // headers JSON 非法则忽略
            }
        }
        return sb.toString();
    }

    /** 写入 per-run 的 gatling.conf，配置 AHC 连接/读取超时。 */
    private void writeGatlingConf(Path runDir, RunRequest req) {
        if (req.connectTimeoutMs() == null && req.readTimeoutMs() == null) {
            return;
        }
        StringBuilder sb = new StringBuilder("gatling {\n  http {\n    ahc {\n");
        if (req.connectTimeoutMs() != null) {
            sb.append("      connectTimeout = ").append(req.connectTimeoutMs()).append('\n');
        }
        if (req.readTimeoutMs() != null) {
            sb.append("      readTimeout = ").append(req.readTimeoutMs()).append('\n');
            sb.append("      requestTimeout = ").append(req.readTimeoutMs()).append('\n');
        }
        sb.append("    }\n  }\n}\n");
        try {
            Path resources = runDir.resolve("src/test/resources");
            Files.createDirectories(resources);
            Files.writeString(resources.resolve("gatling.conf"), sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            // 写入失败不阻断执行（超时配置不生效而已）
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    private static String normalizeModel(String model) {
        if (model == null || model.isBlank()) {
            return "CONCURRENT";
        }
        return model.trim().toUpperCase();
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private String writeScript(Path runDir, String script) throws IOException {
        String className = extract(CLASS_PATTERN, script, 1);
        String pkg = extract(PACKAGE_PATTERN, script, 1);
        String fqcn = (pkg == null ? "" : pkg + ".") + (className == null ? "UploadedSimulation" : className);
        String simpleName = className == null ? "UploadedSimulation" : className;

        Path dir = runDir.resolve("src/test/scala");
        if (pkg != null) {
            dir = dir.resolve(pkg.replace('.', '/'));
        }
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(simpleName + ".scala"), script, StandardCharsets.UTF_8);
        return fqcn;
    }

    private RunReport collect(String runId, Path runDir, int durationSeconds,
                              List<InjectorMetricPoint> injectorMetrics) throws IOException {
        Path reportRoot = findReportRoot(runDir);
        Path stats = reportRoot.resolve("js").resolve("global_stats.json");
        JsonNode root = objectMapper.readTree(stats.toFile());

        long total = root.path("numberOfRequests").path("total").asLong(0);
        long ok = root.path("numberOfRequests").path("ok").asLong(0);
        long ko = root.path("numberOfRequests").path("ko").asLong(0);
        double errorRate = total == 0 ? 0 : (double) ko / total;
        double mean = root.path("meanResponseTime").path("total").asDouble(0);
        double min = root.path("minResponseTime").path("total").asDouble(0);
        double max = root.path("maxResponseTime").path("total").asDouble(0);

        // global_stats.json 默认分位为 50/75/95/99，字段映射随 Gatling 版本略有差异，接入后需核对
        double p50 = percentile(root, "percentiles1");
        double p90 = percentile(root, "percentiles2");
        double p95 = percentile(root, "percentiles3");
        double p99 = percentile(root, "percentiles4");

        String html = Files.readString(reportRoot.resolve("index.html"), StandardCharsets.UTF_8);
        double rps = total / (double) durationSeconds;
        ErrorAnalysis ea = analyzeErrors(reportRoot);
        return new RunReport(runId, min, mean, p50, p90, p95, p99, max,
                total, ok, ko, errorRate, rps, html, injectorMetrics, ea.errors(), ea.timeSeries());
    }

    private record ErrorAnalysis(List<ErrorDetail> errors, List<ErrorTimePoint> timeSeries) {
    }

    /** 解析 simulation.log，错误分类 + 按秒聚合错误时序。 */
    private ErrorAnalysis analyzeErrors(Path reportRoot) {
        Path log = reportRoot.resolve("simulation.log");
        if (!Files.exists(log)) {
            return new ErrorAnalysis(List.of(), List.of());
        }
        Map<String, Long> detailCount = new HashMap<>();
        Map<String, String[]> detailMeta = new HashMap<>();
        List<Long> koTs = new ArrayList<>();
        List<String> koCats = new ArrayList<>();
        long[] minTs = {Long.MAX_VALUE};
        try (Stream<String> lines = Files.lines(log, StandardCharsets.UTF_8)) {
            lines.forEach(line -> {
                String[] p = line.split("\t");
                // REQUEST 行：4=请求名, 5=开始时间戳, 7=状态, 8=状态码, 9=错误信息
                if (p.length < 9 || !"REQUEST".equals(p[0])) {
                    return;
                }
                long ts;
                try {
                    ts = Long.parseLong(p[5].trim());
                } catch (Exception e) {
                    return;
                }
                if (ts < minTs[0]) {
                    minTs[0] = ts;
                }
                if (!"KO".equals(p[7])) {
                    return;
                }
                String requestName = p[4];
                String statusCode = p[8];
                String message = p.length > 9 ? p[9] : "";
                String category = classifyError(statusCode, message);
                String key = requestName + "\u0000" + statusCode + "\u0000" + message;
                detailCount.merge(key, 1L, Long::sum);
                detailMeta.putIfAbsent(key, new String[]{requestName, statusCode, message, category});
                koTs.add(ts);
                koCats.add(category);
            });
        } catch (IOException e) {
            return new ErrorAnalysis(List.of(), List.of());
        }
        List<ErrorDetail> errors = detailCount.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(50)
                .map(e -> {
                    String[] m = detailMeta.get(e.getKey());
                    return new ErrorDetail(m[0], m[1], m[2], m[3], e.getValue());
                })
                .toList();
        long base = minTs[0] == Long.MAX_VALUE ? 0 : minTs[0];
        Map<String, Map<Integer, Long>> tsAgg = new HashMap<>();
        for (int i = 0; i < koTs.size(); i++) {
            int seq = (int) ((koTs.get(i) - base) / 1000);
            tsAgg.computeIfAbsent(koCats.get(i), k -> new HashMap<>()).merge(seq, 1L, Long::sum);
        }
        List<ErrorTimePoint> timeSeries = new ArrayList<>();
        tsAgg.forEach((cat, m) -> m.forEach((seq, c) -> timeSeries.add(new ErrorTimePoint(seq, cat, c))));
        timeSeries.sort((a, b) -> Integer.compare(a.seq(), b.seq()));
        return new ErrorAnalysis(errors, timeSeries);
    }

    /** 错误分类：4xx / 5xx / 连接类 / 响应超时 / 断言失败 / 其他。 */
    private static String classifyError(String statusCode, String message) {
        if (statusCode != null && !statusCode.isBlank()) {
            if (statusCode.startsWith("4")) {
                return "CLIENT_4XX";
            }
            if (statusCode.startsWith("5")) {
                return "SERVER_5XX";
            }
        }
        String m = message == null ? "" : message.toLowerCase();
        if (m.contains("check") && m.contains("fail")) {
            return "ASSERTION";
        }
        if (m.contains("timeout")) {
            if (m.contains("connect") || m.contains("connection")) {
                return "CONNECT_TIMEOUT";
            }
            return "RESPONSE_TIMEOUT";
        }
        if (m.contains("connect") || m.contains("refused") || m.contains("handshake")
                || m.contains("ssl") || m.contains("closed")) {
            return "CONNECTION";
        }
        return "OTHER";
    }

    private double percentile(JsonNode root, String field) {
        JsonNode n = root.path(field);
        return n.isObject() ? n.path("total").asDouble(0) : n.asDouble(0);
    }

    private Path findReportRoot(Path runDir) throws IOException {
        try (var stream = Files.list(runDir.resolve("target").resolve("gatling"))) {
            return stream
                    .filter(Files::isDirectory)
                    .findFirst()
                    .orElseThrow(() -> new IOException("未找到报告目录"));
        }
    }

    private static String extract(Pattern p, String s, int group) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(group) : null;
    }

    private static String drainLog(RunHandle h) {
        String text = h.log.toString();
        // 清空已读日志，实现增量推送（避免重复）
        h.log.setLength(0);
        return text;
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static final class RunHandle {
        volatile String status = "RUNNING";
        volatile String failureReason;
        volatile int durationSeconds;
        final StringBuilder log = new StringBuilder();
        final List<InjectorMetricPoint> injectorMetrics = new ArrayList<>();
        Process process;
        RunReport metrics;
    }
}
