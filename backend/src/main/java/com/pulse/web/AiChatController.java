package com.pulse.web;

import com.pulse.dto.AiChatDtos.ChatRequest;
import com.pulse.dto.AiChatDtos.ChatResponse;
import com.pulse.service.AiChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 大模型对话入口。 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiChatController {

    private final AiChatService aiChatService;

    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest req) {
        return aiChatService.chat(req);
    }
}
