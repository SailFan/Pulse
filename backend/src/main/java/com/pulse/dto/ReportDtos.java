package com.pulse.dto;

import java.time.Instant;
import java.util.List;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record ReportResponse(
            String taskId,
            Double minResponseTime,
            Double meanResponseTime,
            Double p50,
            Double p90,
            Double p95,
            Double p99,
            Double maxResponseTime,
            long totalRequests,
            long successCount,
            long errorCount,
            double errorRate,
            double rps,
            String summaryText,
            List<ErrorDetail> errors,
            List<ErrorTimePoint> errorTimeSeries,
            Instant createdAt) {
    }

    /** 失败请求明细（带错误分类）。 */
    public record ErrorDetail(
            String requestName,
            String statusCode,
            String message,
            String category,
            long count) {
    }

    /** 错误随时间采样点。 */
    public record ErrorTimePoint(int seq, String category, long count) {
    }

    /** 时序采样点：第 seq 秒的即时状态。 */
    public record TimeSeriesPoint(
            int seq,
            int activeUsers,
            double rps,
            double latencyMs,
            double errorRate) {
    }

    /** 系统指标采样点。 */
    public record SystemMetricPoint(int seq, double value) {
    }

    /** 系统指标序列（按指标名分组）。 */
    public record SystemMetricSeries(String metric, List<SystemMetricPoint> points) {
    }
}
