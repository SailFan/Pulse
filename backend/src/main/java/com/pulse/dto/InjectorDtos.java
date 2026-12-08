package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class InjectorDtos {

    private InjectorDtos() {
    }

    public record CreateInjectorRequest(
            @NotBlank(message = "名称不能为空") String name,
            @NotBlank(message = "地址不能为空") String baseUrl) {
    }

    public record InjectorResponse(
            String id,
            String name,
            String baseUrl,
            String status,
            Instant lastHeartbeat,
            Double systemCpu,
            Double processCpu,
            Long memUsedBytes,
            Long memTotalBytes,
            Long netRxBps,
            Long netTxBps,
            Long openFiles,
            Instant createdAt) {
    }
}
