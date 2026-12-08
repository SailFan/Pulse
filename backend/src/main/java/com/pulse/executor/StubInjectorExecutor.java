package com.pulse.executor;

import com.pulse.executor.ExecutionResult.Metrics;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/**
 * 模拟执行器：按所选压力模型（固定并发 / RPS / 阶梯）时序推进，输出日志、进度与模拟指标。
 * 用于无 Docker / 无真实 Gatling 环境时打通「上传脚本 → 执行 → 报告」闭环。
 */
@Component
public class StubInjectorExecutor implements InjectorExecutor {

    @Override
    public ExecutionResult execute(RunRequest req, RunContext ctx) {
        String model = normalizeModel(req.loadModel());
        int ramp = Math.max(0, req.rampSeconds());
        int duration = Math.max(1, req.durationSeconds());
        int totalSteps = ramp + duration;

        double baseLatencyMs = 60 + ThreadLocalRandom.current().nextDouble() * 40;
        long started = System.currentTimeMillis();

        ctx.log("脚本校验通过（" + req.scriptLang() + "），注入环境 baseUrl=" + req.baseUrl());
        if (req.headers() != null && !req.headers().isBlank()) {
            ctx.log("已应用自定义 headers: " + req.headers());
        }
        if (req.connectTimeoutMs() != null || req.readTimeoutMs() != null) {
            ctx.log(String.format("超时配置：connect=%dms read=%dms",
                    req.connectTimeoutMs() == null ? -1 : req.connectTimeoutMs(),
                    req.readTimeoutMs() == null ? -1 : req.readTimeoutMs()));
        }
        ctx.log("压力模型=" + model + "，爬坡=" + ramp + "s，持续=" + duration + "s");

        List<ExecutionResult.Sample> samples = new ArrayList<>();
        double currentRps = 0;
        for (int t = 0; t < totalSteps; t++) {
            if (ctx.isStopRequested()) {
                ctx.log("收到停止指令，正在终止...");
                return new ExecutionResult(false, "手动取消", null, null);
            }
            ctx.progress((int) Math.round(t * 100.0 / totalSteps));
            currentRps = computeCurrentRps(model, req, t, ramp, baseLatencyMs);
            samples.add(new ExecutionResult.Sample(t, currentUsers(model, req, t, ramp),
                    currentRps, baseLatencyMs, 0.0));
            ctx.log(String.format("t=%03ds %s", t, describe(model, req, t, ramp, currentRps, baseLatencyMs)));
            sleepQuietly(1000);
        }

        ctx.progress(100);
        Metrics m = buildMetrics(req, model, duration, baseLatencyMs, currentRps);
        ctx.log(String.format("压测完成：总请求=%d，成功率=%.2f%%，平均耗时=%.1fms，p95=%.1fms，RPS=%.1f",
                m.totalRequests(), (1 - m.errorRate()) * 100, m.mean(), m.p95(), m.rps()));
        return new ExecutionResult(true, null, m, buildReportHtml(req, m, started), samples);
    }

    private double computeCurrentRps(String model, RunRequest req, int t, int ramp, double latencyMs) {
        switch (model) {
            case "RPS": {
                double target = targetRps(req);
                return t < ramp ? target * (t + 1.0) / Math.max(1, ramp) : target;
            }
            case "STEPS":
                return currentUsersSteps(req, t) * 1000.0 / latencyMs;
            default: {
                int users = concurrentUsers(req, t, ramp);
                return users * 1000.0 / latencyMs;
            }
        }
    }

    private int currentUsers(String model, RunRequest req, int t, int ramp) {
        if ("STEPS".equals(model)) {
            return currentUsersSteps(req, t);
        }
        if ("RPS".equals(model)) {
            return 0;
        }
        return concurrentUsers(req, t, ramp);
    }

    private String describe(String model, RunRequest req, int t, int ramp, double rps, double latencyMs) {
        if ("RPS".equals(model)) {
            return String.format("rps=%.1f (目标 %d) latency=%.1fms", rps, targetRps(req), latencyMs);
        }
        int users = "STEPS".equals(model) ? currentUsersSteps(req, t) : concurrentUsers(req, t, ramp);
        return String.format("activeUsers=%-6d rps=%.1f latency=%.1fms", users, rps, latencyMs);
    }

    private int concurrentUsers(RunRequest req, int t, int ramp) {
        return t < ramp
                ? (int) Math.round(req.concurrency() * (t + 1.0) / Math.max(1, ramp))
                : req.concurrency();
    }

    private int currentUsersSteps(RunRequest req, int t) {
        int start = req.concurrency();
        int stepUsers = req.stepUsers() == null ? start : req.stepUsers();
        int stepDur = req.stepDurationSeconds() == null ? 10 : Math.max(1, req.stepDurationSeconds());
        long users = (long) start + (long) (t / stepDur) * stepUsers;
        return (int) Math.min(users, Integer.MAX_VALUE);
    }

    private int targetRps(RunRequest req) {
        return req.targetRps() == null ? req.concurrency() : req.targetRps();
    }

    private String normalizeModel(String model) {
        if (model == null || model.isBlank()) {
            return "CONCURRENT";
        }
        return model.trim().toUpperCase();
    }

    private Metrics buildMetrics(RunRequest req, String model, int duration, double baseLatencyMs, double finalRps) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double mean = baseLatencyMs + r.nextDouble() * 30;
        double min = mean * 0.4;
        double p50 = mean * 0.95;
        double p90 = mean * 1.2;
        double p95 = mean * 1.35;
        double p99 = mean * 1.8;
        double max = mean * 3;
        double rps;
        long totalRequests;
        if ("RPS".equals(model)) {
            rps = targetRps(req);
            totalRequests = (long) (rps * duration);
        } else {
            rps = finalRps;
            totalRequests = (long) (rps * duration);
        }
        double errorRate = 0.005 + r.nextDouble() * 0.02;
        long errorCount = (long) (totalRequests * errorRate);
        long successCount = totalRequests - errorCount;
        return new Metrics(min, mean, p50, p90, p95, p99, max,
                totalRequests, successCount, errorCount, errorRate, rps);
    }

    private String buildReportHtml(RunRequest req, Metrics m, long started) {
        String template = """
                <!DOCTYPE html>
                <html lang="zh">
                <head>
                  <meta charset="UTF-8">
                  <title>Pulse 压测报告</title>
                  <style>
                    body { font-family: -apple-system, "Segoe UI", "Microsoft YaHei", sans-serif; margin: 40px; color: #1f2937; }
                    h1 { font-size: 22px; margin-bottom: 4px; }
                    .sub { color: #6b7280; font-size: 13px; margin-bottom: 24px; }
                    .grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
                    .card { border: 1px solid #e5e7eb; border-radius: 8px; padding: 14px 16px; }
                    .card .label { font-size: 12px; color: #6b7280; }
                    .card .value { font-size: 22px; font-weight: 600; margin-top: 4px; }
                    table { width: 100%; border-collapse: collapse; margin-top: 24px; font-size: 13px; }
                    th, td { border: 1px solid #e5e7eb; padding: 8px 10px; text-align: left; }
                    th { background: #f9fafb; }
                    .note { margin-top: 24px; font-size: 12px; color: #9ca3af; }
                  </style>
                </head>
                <body>
                  <h1>Gatling 压测报告</h1>
                  <div class="sub">{{taskId}} · {{baseUrl}} · {{createdAt}}</div>
                  <div class="grid">
                    <div class="card"><div class="label">总请求数</div><div class="value">{{total}}</div></div>
                    <div class="card"><div class="label">成功率</div><div class="value">{{successRate}}</div></div>
                    <div class="card"><div class="label">平均响应时间</div><div class="value">{{mean}} ms</div></div>
                    <div class="card"><div class="label">p95</div><div class="value">{{p95}} ms</div></div>
                  </div>
                  <table>
                    <tr><th>响应时间 (ms)</th><th>min</th><th>mean</th><th>p50</th><th>p90</th><th>p95</th><th>p99</th><th>max</th></tr>
                    <tr><td></td><td>{{min}}</td><td>{{mean}}</td><td>{{p50}}</td><td>{{p90}}</td><td>{{p95}}</td><td>{{p99}}</td><td>{{max}}</td></tr>
                    <tr><th>请求数</th><td colspan="7">成功 {{success}} / 失败 {{error}}（错误率 {{errorRate}}），RPS {{rps}}</td></tr>
                  </table>
                  <div class="note">本报告由 Pulse 平台生成。当前为模拟执行器（stub）产出，接入真实 Gatling Injector 后为原生报告。</div>
                </body>
                </html>
                """;
        return template
                .replace("{{taskId}}", "任务 " + req.taskId())
                .replace("{{baseUrl}}", req.baseUrl())
                .replace("{{createdAt}}", Instant.ofEpochMilli(started).toString())
                .replace("{{total}}", String.valueOf(m.totalRequests()))
                .replace("{{successRate}}", String.format("%.2f%%", (1 - m.errorRate()) * 100))
                .replace("{{min}}", f(m.min()))
                .replace("{{mean}}", f(m.mean()))
                .replace("{{p50}}", f(m.p50()))
                .replace("{{p90}}", f(m.p90()))
                .replace("{{p95}}", f(m.p95()))
                .replace("{{p99}}", f(m.p99()))
                .replace("{{max}}", f(m.max()))
                .replace("{{success}}", String.valueOf(m.successCount()))
                .replace("{{error}}", String.valueOf(m.errorCount()))
                .replace("{{errorRate}}", f(m.errorRate() * 100) + "%")
                .replace("{{rps}}", f(m.rps()));
    }

    private static String f(double v) {
        return String.format("%.1f", v);
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
