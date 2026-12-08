package com.pulse.injector.dto;

import java.util.List;

public final class RunDtos {

    private RunDtos() {
    }

    public record RunRequest(
            String scriptContent,
            String scriptLang,
            String baseUrl,
            String headers,
            Integer connectTimeoutMs,
            Integer readTimeoutMs,
            String loadModel,
            int concurrency,
            int durationSeconds,
            int rampSeconds,
            Integer targetRps,
            Integer stepUsers,
            Integer stepDurationSeconds,
            String testDataContent,
            String testDataFormat) {
    }

    public record RunStatus(
            String runId,
            String status,
            String log,
            String failureReason) {
    }

    /** injector 自身资源采样点。 */
    public record InjectorMetricPoint(
            int seq,
            double systemCpuLoad,
            double processCpuLoad,
            long memUsedBytes,
            long netRxBps,
            long netTxBps,
            long openFiles) {
    }

    /** 失败请求明细（按请求名 + 状态码 + 错误信息聚合）。 */
    public record ErrorDetail(
            String requestName,
            String statusCode,
            String message,
            long count) {
    }

    public record RunReport(
            String runId,
            Double min,
            Double mean,
            Double p50,
            Double p90,
            Double p95,
            Double p99,
            Double max,
            long totalRequests,
            long successCount,
            long errorCount,
            double errorRate,
            double rps,
            String html,
            List<InjectorMetricPoint> injectorMetrics,
            List<ErrorDetail> errors) {
    }
}
