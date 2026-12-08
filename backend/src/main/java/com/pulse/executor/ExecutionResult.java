package com.pulse.executor;

import java.util.List;

/**
 * 执行结果。success=false 时 metrics/reportHtml 可为 null。
 */
public record ExecutionResult(
        boolean success,
        String failureReason,
        Metrics metrics,
        String reportHtml,
        List<Sample> samples,
        List<SystemMetricSample> systemMetrics,
        List<ErrorDetail> errors) {

    /** 便捷构造：无时序采样、无系统指标、无失败明细。 */
    public ExecutionResult(boolean success, String failureReason, Metrics metrics, String reportHtml) {
        this(success, failureReason, metrics, reportHtml, List.of(), List.of(), List.of());
    }

    /** 便捷构造：带时序采样、无系统指标、无失败明细。 */
    public ExecutionResult(boolean success, String failureReason, Metrics metrics, String reportHtml,
                           List<Sample> samples) {
        this(success, failureReason, metrics, reportHtml, samples, List.of(), List.of());
    }

    /** 便捷构造：带时序采样与系统指标、无失败明细。 */
    public ExecutionResult(boolean success, String failureReason, Metrics metrics, String reportHtml,
                           List<Sample> samples, List<SystemMetricSample> systemMetrics) {
        this(success, failureReason, metrics, reportHtml, samples, systemMetrics, List.of());
    }

    public record Metrics(
            double min,
            double mean,
            double p50,
            double p90,
            double p95,
            double p99,
            double max,
            long totalRequests,
            long successCount,
            long errorCount,
            double errorRate,
            double rps) {
    }

    /** 时序采样点：第 seq 秒的即时状态。 */
    public record Sample(
            int seq,
            int activeUsers,
            double rps,
            double latencyMs,
            double errorRate) {
    }

    /** 系统指标采样点（injector 自采集等，metric 为指标名）。 */
    public record SystemMetricSample(int seq, String metric, double value) {
    }

    /** 失败请求明细（按请求名 + 状态码 + 错误信息聚合）。 */
    public record ErrorDetail(String requestName, String statusCode, String message, long count) {
    }
}
