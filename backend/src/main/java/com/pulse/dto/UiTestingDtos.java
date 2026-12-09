package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;

public final class UiTestingDtos {

    private UiTestingDtos() {
    }

    public record UiCaseRequest(
            @NotBlank(message = "用例名不能为空") String name,
            String description,
            String browser,
            String steps,
            String ciWebhook,
            String ciToken,
            String executorType,
            String runnerId,
            String variables) {
    }

    public record UiCaseResponse(
            String id,
            String name,
            String description,
            String browser,
            String steps,
            int stepCount,
            String ciWebhook,
            boolean ciEnabled,
            String executorType,
            String runnerId,
            String variables,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record UiRunResponse(
            String id,
            String caseId,
            String caseName,
            String status,
            String triggerType,
            String message,
            String runnerId,
            java.util.List<java.util.Map<String, Object>> steps,
            java.util.List<java.util.Map<String, Object>> artifacts,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record TriggerUiRequest(String environmentId, String triggerType, String runnerId) {
    }

    public record UiRunCallbackRequest(String status, String message) {
    }

    /** 触发 CI 时发送的载荷。 */
    public record CiPayload(
            String runId,
            String caseId,
            String caseName,
            String browser,
            String steps,
            String baseUrl,
            List<String> tags) {
    }
}
