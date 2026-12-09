package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;

public final class EnvironmentDtos {

    private EnvironmentDtos() {
    }

    public record CreateEnvironmentRequest(
            @NotBlank(message = "环境名不能为空") String name,
            @NotBlank(message = "环境类型不能为空") String type,
            @NotBlank(message = "baseUrl 不能为空") String baseUrl,
            String description,
            String headers,
            String variables,
            Integer connectTimeoutMs,
            Integer readTimeoutMs,
            String credentialId) {
    }

    public record EnvironmentResponse(
            String id,
            String name,
            String type,
            String baseUrl,
            String description,
            String headers,
            String variables,
            Integer connectTimeoutMs,
            Integer readTimeoutMs,
            String credentialId) {
    }
}
