package com.pulse.dto;

import com.pulse.dto.TaskDtos.TaskResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;

public final class PlanDtos {

    private PlanDtos() {
    }

    public record CreatePlanRequest(
            @NotBlank(message = "计划名不能为空") String name,
            String description,
            @NotBlank(message = "脚本不能为空") String scriptId,
            @NotBlank(message = "环境不能为空") String environmentId,
            Double targetP95,
            Double targetErrorRate,
            String monitorBaseUrl,
            String monitorQueries,
            String testDataId) {
    }

    public record PlanResponse(
            String id,
            String name,
            String description,
            String scriptId,
            String environmentId,
            String status,
            Double targetP95,
            Double targetErrorRate,
            String monitorBaseUrl,
            String monitorQueries,
            String testDataId,
            String testDataName,
            int runCount,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record PlanDetail(
            String id,
            String name,
            String description,
            String scriptId,
            String environmentId,
            String status,
            Double targetP95,
            Double targetErrorRate,
            String monitorBaseUrl,
            String monitorQueries,
            String testDataId,
            String testDataName,
            Instant createdAt,
            Instant updatedAt,
            List<TaskResponse> runs) {
    }

    public record CreateRunRequest(
            @NotBlank(message = "执行名称不能为空") String name,
            @Min(value = 1, message = "并发数至少为 1") @Max(value = 1_000_000) int concurrency,
            @Min(value = 1, message = "持续时长至少 1 秒") @Max(value = 86_400) int durationSeconds,
            @Min(value = 0) @Max(value = 3_600) int rampSeconds,
            String loadModel,
            Integer targetRps,
            Integer stepUsers,
            Integer stepDurationSeconds) {
    }

    /** 计划下某次成功执行的指标快照，用于趋势对比图表。 */
    public record TrendPoint(
            String taskId,
            String taskName,
            Instant createdAt,
            int concurrency,
            int durationSeconds,
            int rampSeconds,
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
}
