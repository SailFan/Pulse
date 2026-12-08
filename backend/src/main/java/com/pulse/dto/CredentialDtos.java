package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class CredentialDtos {

    private CredentialDtos() {
    }

    public record CreateCredentialRequest(
            @NotBlank(message = "名称不能为空") String name,
            @NotBlank(message = "凭证类型不能为空") String credentialType,
            String username,
            String secret,
            String description,
            String endpoint,
            String model) {
    }

    /** 对外响应不返回 secret 明文，仅告知是否已设置。 */
    public record CredentialResponse(
            String id,
            String name,
            String credentialType,
            String username,
            boolean hasSecret,
            String description,
            String endpoint,
            String model,
            Instant createdAt,
            Instant updatedAt) {
    }
}
