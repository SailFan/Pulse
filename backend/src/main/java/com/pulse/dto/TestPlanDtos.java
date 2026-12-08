package com.pulse.dto;

import com.pulse.dto.TaskDtos.TaskResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;

public final class TestPlanDtos {

    private TestPlanDtos() {
    }

    public record CreateTestPlanRequest(
            @NotBlank(message = "计划名不能为空") String name,
            String description,
            List<String> scenarioIds) {
    }

    public record TestPlanResponse(
            String id,
            String name,
            String description,
            int itemCount,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record TestPlanDetail(
            String id,
            String name,
            String description,
            Instant createdAt,
            Instant updatedAt,
            List<TestPlanItemResponse> items) {
    }

    public record TestPlanItemResponse(
            String id,
            String itemType,
            String refId,
            String refName,
            int seq) {
    }

    /** 执行测试计划的统一压力参数（应用到所有性能场景）。 */
    public record RunTestPlanRequest(
            @Min(value = 1, message = "并发数至少为 1") @Max(value = 1_000_000) int concurrency,
            @Min(value = 1, message = "持续时长至少 1 秒") @Max(value = 86_400) int durationSeconds,
            @Min(value = 0) @Max(value = 3_600) int rampSeconds,
            String loadModel) {
    }
}
