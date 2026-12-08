package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class TestDataDtos {

    private TestDataDtos() {
    }

    public record CreateTestDataRequest(
            @NotBlank(message = "名称不能为空") String name,
            String description,
            @NotBlank(message = "数据类型不能为空") String dataType,
            String content) {
    }

    public record TestDataResponse(
            String id,
            String name,
            String description,
            String dataType,
            int contentLength,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record TestDataDetail(
            String id,
            String name,
            String description,
            String dataType,
            String content,
            Instant createdAt,
            Instant updatedAt) {
    }
}
