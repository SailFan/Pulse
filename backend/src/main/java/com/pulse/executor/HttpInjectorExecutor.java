package com.pulse.executor;

import com.pulse.executor.ExecutionResult.Metrics;
import com.pulse.service.InjectorService;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 对接真实 injector 服务（injector/ 模块）。阶段二启用：
 * 设置 {@code pulse.executor.type=http-injector} 并启动 injector 服务。
 * injector 契约：POST /api/run 启动，GET /api/run/{runId} 查询状态与增量日志，
 * POST /api/run/{runId}/stop 停止，GET /api/run/{runId}/report 拉取指标与原生报告 HTML。
 */
@Component
public class HttpInjectorExecutor implements InjectorExecutor {

    private final RestTemplate rest;
    private final String defaultBaseUrl;
    private final InjectorService injectorService;

    public HttpInjectorExecutor(RestTemplateBuilder builder,
                                @Value("${pulse.injector.base-url}") String defaultBaseUrl,
                                InjectorService injectorService) {
        this.rest = builder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(30))
                .build();
        this.defaultBaseUrl = defaultBaseUrl;
        this.injectorService = injectorService;
    }

    @Override
    @SuppressWarnings("unchecked")
    public ExecutionResult execute(RunRequest req, RunContext ctx) {
        String baseUrl = injectorService.resolveBaseUrl(defaultBaseUrl);
        Map<String, Object> body = new HashMap<>();
        body.put("scriptContent", req.scriptContent());
        body.put("scriptLang", req.scriptLang());
        body.put("baseUrl", req.baseUrl());
        body.put("headers", req.headers());
        body.put("connectTimeoutMs", req.connectTimeoutMs());
        body.put("readTimeoutMs", req.readTimeoutMs());
        body.put("loadModel", req.loadModel());
        body.put("concurrency", req.concurrency());
        body.put("durationSeconds", req.durationSeconds());
        body.put("rampSeconds", req.rampSeconds());
        body.put("targetRps", req.targetRps());
        body.put("stepUsers", req.stepUsers());
        body.put("stepDurationSeconds", req.stepDurationSeconds());
        body.put("testDataContent", req.testDataContent());
        body.put("testDataFormat", req.testDataFormat());
        body.put("feederStrategy", req.feederStrategy());

        Map<String, Object> start = rest.postForObject(baseUrl + "/api/run", body, Map.class);
        if (start == null || start.get("runId") == null) {
            return new ExecutionResult(false, "injector 启动失败", null, null);
        }
        String runId = (String) start.get("runId");
        ctx.log("已提交到 injector，runId=" + runId);

        while (true) {
            if (ctx.isStopRequested()) {
                try {
                    rest.postForEntity(baseUrl + "/api/run/" + runId + "/stop", null, Void.class);
                } catch (Exception ignored) {
                    // 停止失败不阻塞
                }
                return new ExecutionResult(false, "手动取消", null, null);
            }

            ResponseEntity<Map> resp;
            try {
                resp = rest.getForEntity(baseUrl + "/api/run/" + runId, Map.class);
            } catch (Exception e) {
                return new ExecutionResult(false, "连接失败: " + e.getMessage(), null, null);
            }
            Map<String, Object> status = resp.getBody();
            if (status == null) {
                return new ExecutionResult(false, "injector 状态异常", null, null);
            }
            String st = String.valueOf(status.get("status"));
            if (status.get("log") instanceof String s && !s.isBlank()) {
                ctx.log(s);
            }
            if ("SUCCESS".equals(st) || "FAILED".equals(st) || "CANCELED".equals(st)) {
                if ("SUCCESS".equals(st)) {
                    Map<String, Object> report = rest.getForObject(baseUrl + "/api/run/" + runId + "/report", Map.class);
                    if (report == null) {
                        return new ExecutionResult(false, "报告拉取失败", null, null);
                    }
                    return new ExecutionResult(true, null, toMetrics(report),
                            String.valueOf(report.get("html")), List.of(), toSystemMetrics(report),
                            toErrors(report), toErrorTimeSeries(report));
                }
                String reason = status.get("failureReason") == null ? st : String.valueOf(status.get("failureReason"));
                return new ExecutionResult(false, reason, null, null);
            }
            sleepQuietly(2000);
        }
    }

    private Metrics toMetrics(Map<String, Object> m) {
        return new Metrics(
                num(m, "min"), num(m, "mean"), num(m, "p50"), num(m, "p90"),
                num(m, "p95"), num(m, "p99"), num(m, "max"),
                (long) num(m, "totalRequests"),
                (long) num(m, "successCount"),
                (long) num(m, "errorCount"),
                num(m, "errorRate"),
                num(m, "rps"));
    }

    private static double num(Map<?, ?> m, String key) {
        Object v = m.get(key);
        return v instanceof Number n ? n.doubleValue() : 0;
    }

    private List<ExecutionResult.SystemMetricSample> toSystemMetrics(Map<String, Object> report) {
        List<ExecutionResult.SystemMetricSample> list = new ArrayList<>();
        Object raw = report.get("injectorMetrics");
        if (!(raw instanceof List<?> items)) {
            return list;
        }
        for (Object o : items) {
            if (!(o instanceof Map<?, ?> m)) {
                continue;
            }
            int seq = (int) num(m, "seq");
            add(list, seq, "injector.systemCpu", num(m, "systemCpuLoad"));
            add(list, seq, "injector.processCpu", num(m, "processCpuLoad"));
            add(list, seq, "injector.memUsedMB", num(m, "memUsedBytes") / 1024.0 / 1024.0);
            add(list, seq, "injector.netRxBps", num(m, "netRxBps"));
            add(list, seq, "injector.netTxBps", num(m, "netTxBps"));
            add(list, seq, "injector.openFiles", num(m, "openFiles"));
        }
        return list;
    }

    private static void add(List<ExecutionResult.SystemMetricSample> list, int seq, String metric, double value) {
        list.add(new ExecutionResult.SystemMetricSample(seq, metric, value));
    }

    private List<ExecutionResult.ErrorDetail> toErrors(Map<String, Object> report) {
        List<ExecutionResult.ErrorDetail> list = new ArrayList<>();
        Object raw = report.get("errors");
        if (!(raw instanceof List<?> items)) {
            return list;
        }
        for (Object o : items) {
            if (!(o instanceof Map<?, ?> m)) {
                continue;
            }
            String name = m.get("requestName") == null ? "" : String.valueOf(m.get("requestName"));
            String code = m.get("statusCode") == null ? "" : String.valueOf(m.get("statusCode"));
            String msg = m.get("message") == null ? "" : String.valueOf(m.get("message"));
            String cat = m.get("category") == null ? "OTHER" : String.valueOf(m.get("category"));
            list.add(new ExecutionResult.ErrorDetail(name, code, msg, cat, (long) num(m, "count")));
        }
        return list;
    }

    private List<ExecutionResult.ErrorTimePoint> toErrorTimeSeries(Map<String, Object> report) {
        List<ExecutionResult.ErrorTimePoint> list = new ArrayList<>();
        Object raw = report.get("errorTimeSeries");
        if (!(raw instanceof List<?> items)) {
            return list;
        }
        for (Object o : items) {
            if (!(o instanceof Map<?, ?> m)) {
                continue;
            }
            String cat = m.get("category") == null ? "OTHER" : String.valueOf(m.get("category"));
            list.add(new ExecutionResult.ErrorTimePoint((int) num(m, "seq"), cat, (long) num(m, "count")));
        }
        return list;
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
