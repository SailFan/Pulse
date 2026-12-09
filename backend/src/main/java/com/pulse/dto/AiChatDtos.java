package com.pulse.dto;

import java.util.List;

public final class AiChatDtos {

    private AiChatDtos() {
    }

    public record ChatMessage(String role, String content) {
    }

    /** 对话请求：前端维护历史（user/assistant），工具调用由后端内部完成。 */
    public record ChatRequest(
            String credentialId,
            List<ChatMessage> messages) {
    }

    /** 一次工具调用轨迹，前端用于展示"模型做了什么"。 */
    public record ToolTrace(
            String name,
            String arguments,
            String result,
            boolean success) {
    }

    public record ChatResponse(
            String content,
            List<ToolTrace> tools) {
    }
}
