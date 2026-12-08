package com.pulse.dto;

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
            String environmentId,
            List<String> scenarioIds,
            List<PlanItemInput> items) {
    }

    /** 计划项输入：itemType = PERF / API / UI，refId 指向对应模块 id。 */
    public record PlanItemInput(String itemType, String refId) {
    }

    public record TestPlanResponse(
            String id,
            String name,
            String description,
            String planType,
            String environmentId,
            int itemCount,
            boolean scheduleEnabled,
            String scheduleCron,
            Instant lastTriggeredAt,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record TestPlanDetail(
            String id,
            String name,
            String description,
            String planType,
            String environmentId,
            boolean scheduleEnabled,
            String scheduleCron,
            Instant lastTriggeredAt,
            Instant createdAt,
            Instant updatedAt,
            List<TestPlanItemResponse> items,
            List<TestPlanResult> taskResults) {
    }

    public record ScheduleRequest(boolean enabled, String cron) {
    }

    public record TestPlanItemResponse(
            String id,
            String itemType,
            String refId,
            String refName,
            int seq) {
    }

    /** 测试计划下某次执行的结果（含报告关键指标 + 错误分类统计）。 */
    public record TestPlanResult(
            String taskId,
            String taskName,
            String status,
            String assertionResult,
            int concurrency,
            int durationSeconds,
            Instant createdAt,
            Long totalRequests,
            Double rps,
            Double meanResponseTime,
            Double p50,
            Double p95,
            Double p99,
            Double errorRate,
            List<ErrorCategoryStat> errorCategories) {
    }

    /** 错误分类统计：数量 + 占比。 */
    public record ErrorCategoryStat(String category, long count, double ratio) {
    }

    /** 执行测试计划的统一压力参数。 */
    public record RunTestPlanRequest(
            @Min(value = 1, message = "并发数至少为 1") @Max(value = 1_000_000) int concurrency,
            @Min(value = 1, message = "持续时长至少 1 秒") @Max(value = 86_400) int durationSeconds,
            @Min(value = 0) @Max(value = 3_600) int rampSeconds,
            String loadModel,
            String environmentId) {
    }
}
