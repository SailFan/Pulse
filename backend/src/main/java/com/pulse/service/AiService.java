package com.pulse.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * AI 分析服务：调用 OpenAI 兼容的 Chat Completions 接口（如 Kimi / Moonshot）。
 */
@Service
public class AiService {

    private final RestTemplate rest;

    public AiService() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(10_000);
        f.setReadTimeout(300_000);
        this.rest = new RestTemplate(f);
    }

    public String chat(String endpoint, String apiKey, String model, String prompt) {
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "user", "content", prompt)));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        JsonNode resp = rest.postForObject(endpoint, entity, JsonNode.class);
        if (resp == null) {
            return "AI 无响应";
        }
        JsonNode choices = resp.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            return "AI 返回异常: " + resp;
        }
        return choices.get(0).path("message").path("content").asText();
    }
}
