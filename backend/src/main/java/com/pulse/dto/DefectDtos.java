package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class DefectDtos {

    private DefectDtos() {
    }

    public record CreateDefectRequest(
            @NotBlank(message = "标题不能为空") String title,
            String description,
            @NotBlank(message = "严重程度不能为空") String severity,
            String status,
            String relatedTaskId) {
    }

    public record DefectResponse(
            String id,
            String title,
            String description,
            String severity,
            String status,
            String relatedTaskId,
            Instant createdAt,
            Instant updatedAt) {
    }
}
