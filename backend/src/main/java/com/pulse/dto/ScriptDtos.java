package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class ScriptDtos {

    private ScriptDtos() {
    }

    public record CreateScriptRequest(
            @NotBlank(message = "脚本名不能为空") String name,
            String description,
            @NotBlank(message = "脚本语言不能为空") String lang,
            @NotBlank(message = "脚本内容不能为空") @Size(max = 1_000_000) String content) {
    }

    public record CreateVersionRequest(
            @NotBlank(message = "脚本内容不能为空") @Size(max = 1_000_000) String content,
            String changeNote) {
    }

    public record ScriptResponse(
            String id,
            String name,
            String description,
            String lang,
            int currentVersion,
            Instant createdAt,
            Instant updatedAt,
            int contentLength,
            String testDataId,
            String testDataName,
            String feederStrategy) {
    }

    public record ScriptDetail(
            String id,
            String name,
            String description,
            String lang,
            String content,
            int currentVersion,
            Instant createdAt,
            Instant updatedAt,
            String testDataId,
            String testDataName,
            String feederStrategy) {
    }

    /** 绑定/解绑脚本级测试数据。testDataId 为空表示不绑定。 */
    public record BindDataRequest(String testDataId, String feederStrategy) {
    }

    public record ScriptVersionResponse(
            String scriptId,
            int version,
            String changeNote,
            int contentLength,
            Instant createdAt) {
    }

    public record ScriptVersionDetail(
            String scriptId,
            int version,
            String content,
            String changeNote,
            Instant createdAt) {
    }
}
