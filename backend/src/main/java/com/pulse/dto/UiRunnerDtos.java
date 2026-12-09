package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class UiRunnerDtos {

    private UiRunnerDtos() {
    }

    public record CreateUiRunnerRequest(
            @NotBlank(message = "名称不能为空") String name,
            @NotBlank(message = "地址不能为空") String baseUrl) {
    }

    public record UiRunnerResponse(
            String id,
            String name,
            String baseUrl,
            String status,
            Instant lastHeartbeat,
            String browser,
            String version,
            Double systemCpu,
            Long memUsedBytes,
            Long memTotalBytes,
            Instant createdAt) {
    }
}
