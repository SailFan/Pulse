package com.pulse.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class TaskDtos {

    private TaskDtos() {
    }

    public record SubmitTaskRequest(
            @NotBlank(message = "任务名不能为空") String name,
            @NotBlank(message = "脚本不能为空") String scriptId,
            @NotBlank(message = "环境不能为空") String environmentId,
            @Min(value = 1, message = "并发数至少为 1") @Max(value = 1_000_000) int concurrency,
            @Min(value = 1, message = "持续时长至少 1 秒") @Max(value = 86_400) int durationSeconds,
            @Min(value = 0) @Max(value = 3_600) int rampSeconds,
            String planId,
            Double targetP95,
            Double targetErrorRate,
            String loadModel,
            Integer targetRps,
            Integer stepUsers,
            Integer stepDurationSeconds,
            String monitorBaseUrl,
            String monitorQueries,
            String testDataId,
            String testPlanId) {
    }

    public record TaskResponse(
            String id,
            String name,
            String status,
            String scriptId,
            String environmentId,
            int concurrency,
            int durationSeconds,
            int rampSeconds,
            int progress,
            String failureReason,
            Instant createdAt,
            Instant startedAt,
            Instant finishedAt,
            String planId,
            Integer scriptVersion,
            Double targetP95,
            Double targetErrorRate,
            String assertionResult,
            String assertionSummary,
            String loadModel,
            Integer targetRps,
            Integer stepUsers,
            Integer stepDurationSeconds,
            String monitorBaseUrl,
            String monitorQueries,
            String testDataId,
            String testPlanId) {
    }
}
