package com.pulse.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.Credential;
import com.pulse.dto.AiChatDtos.ChatMessage;
import com.pulse.dto.AiChatDtos.ChatRequest;
import com.pulse.dto.AiChatDtos.ChatResponse;
import com.pulse.dto.AiChatDtos.ToolTrace;
import com.pulse.repository.CredentialRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

/**
 * 大模型对话：OpenAI 兼容 Chat Completions + Function Calling。
 * 模型可以在对话中调用平台工具（查询/创建/修改接口与用例集合），由后端执行后把结果回传。
 */
@Service
@RequiredArgsConstructor
public class AiChatService {

    private static final int MAX_TOOL_ROUNDS = 8;

    private final CredentialRepository credentialRepository;
    private final AiToolService toolService;
    private final ObjectMapper objectMapper;

    private final RestTemplate rest = createRestTemplate();

    private static RestTemplate createRestTemplate() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(10_000);
        f.setReadTimeout(300_000);
        return new RestTemplate(f);
    }

    private static final String SYSTEM_PROMPT = String.join("\n",
            "你是 Pulse 测试平台的 AI 助手，帮助用户管理接口和用例集合。",
            "你可以调用工具查询服务/接口/用例集合，也可以创建或修改接口、创建用例集合、把接口加入集合。",
            "规则：",
            "1) 需要平台数据时必须先调用工具，不要臆造 id、路径或名称；",
            "2) 创建或修改前，如果缺少必要信息（如服务名、路径），先向用户确认；",
            "3) 工具返回失败时，向用户说明原因并给出可执行的下一步；",
            "4) 回复使用中文 Markdown，简洁清晰，创建/修改成功后说明改了哪些字段；",
            "5) 你没有删除权限，也不要尝试删除任何数据。");

    private static final String TOOLS_JSON = """
            [
              {
                "type": "function",
                "function": {
                  "name": "list_api_services",
                  "description": "列出平台所有服务及每个服务的接口数量、目录列表",
                  "parameters": { "type": "object", "properties": {}, "required": [] }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "list_apis",
                  "description": "查询接口定义列表，可按服务名、关键字（名称或路径）、HTTP 方法过滤",
                  "parameters": {
                    "type": "object",
                    "properties": {
                      "serviceName": { "type": "string", "description": "服务名，精确匹配" },
                      "keyword": { "type": "string", "description": "接口名或路径关键字" },
                      "method": { "type": "string", "description": "HTTP 方法，如 GET/POST" }
                    },
                    "required": []
                  }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "get_api",
                  "description": "按 id 或接口名获取接口详情（含 headers、queryParams、body、前置脚本）",
                  "parameters": {
                    "type": "object",
                    "properties": {
                      "apiId": { "type": "string" },
                      "name": { "type": "string" }
                    },
                    "required": []
                  }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "create_api",
                  "description": "创建接口定义。headers/queryParams 传 JSON 字符串；body 传原始文本",
                  "parameters": {
                    "type": "object",
                    "properties": {
                      "name": { "type": "string", "description": "接口名" },
                      "method": { "type": "string", "description": "HTTP 方法" },
                      "path": { "type": "string", "description": "相对路径，如 /api/orders" },
                      "serviceName": { "type": "string", "description": "所属服务名，不存在时会报错并返回可用服务" },
                      "directoryName": { "type": "string", "description": "目录名，可选" },
                      "description": { "type": "string" },
                      "headers": { "type": "string", "description": "JSON 字符串，如 {\\"Content-Type\\":\\"application/json\\"}" },
                      "queryParams": { "type": "string", "description": "JSON 字符串" },
                      "body": { "type": "string" },
                      "preRequestScript": { "type": "string", "description": "前置脚本（JS）" }
                    },
                    "required": ["name", "method", "path"]
                  }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "update_api",
                  "description": "修改接口定义，只传需要修改的字段",
                  "parameters": {
                    "type": "object",
                    "properties": {
                      "apiId": { "type": "string", "description": "接口 id（优先）" },
                      "name": { "type": "string", "description": "接口名（找不到 id 时可用来定位）" },
                      "newName": { "type": "string", "description": "改名后的接口名" },
                      "method": { "type": "string" },
                      "path": { "type": "string" },
                      "serviceName": { "type": "string" },
                      "directoryName": { "type": "string" },
                      "description": { "type": "string" },
                      "headers": { "type": "string" },
                      "queryParams": { "type": "string" },
                      "body": { "type": "string" },
                      "preRequestScript": { "type": "string" }
                    },
                    "required": []
                  }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "list_collections",
                  "description": "列出所有接口用例集合",
                  "parameters": { "type": "object", "properties": {}, "required": [] }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "get_collection",
                  "description": "获取用例集合详情（包含集合内接口列表）",
                  "parameters": {
                    "type": "object",
                    "properties": {
                      "collectionId": { "type": "string" },
                      "name": { "type": "string" }
                    },
                    "required": []
                  }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "create_collection",
                  "description": "创建用例集合，可同时加入若干接口",
                  "parameters": {
                    "type": "object",
                    "properties": {
                      "name": { "type": "string" },
                      "description": { "type": "string" },
                      "apiIds": { "type": "array", "items": { "type": "string" } }
                    },
                    "required": ["name"]
                  }
                }
              },
              {
                "type": "function",
                "function": {
                  "name": "add_apis_to_collection",
                  "description": "把接口加入已有用例集合",
                  "parameters": {
                    "type": "object",
                    "properties": {
                      "collectionId": { "type": "string" },
                      "collectionName": { "type": "string" },
                      "apiIds": { "type": "array", "items": { "type": "string" } },
                      "apiNames": { "type": "array", "items": { "type": "string" } }
                    },
                    "required": []
                  }
                }
              }
            ]
            """;

    public ChatResponse chat(ChatRequest req) {
        if (req == null || req.messages() == null || req.messages().isEmpty()) {
            throw ApiException.badRequest("消息不能为空");
        }
        Credential cred = credentialRepository.findById(req.credentialId())
                .orElseThrow(() -> ApiException.badRequest("AI 凭证不存在: " + req.credentialId()));
        if (cred.getEndpoint() == null || cred.getEndpoint().isBlank()) {
            throw ApiException.badRequest("凭证未配置 AI endpoint");
        }
        if (cred.getSecret() == null || cred.getSecret().isBlank()) {
            throw ApiException.badRequest("凭证未配置 API Key");
        }
        if (cred.getModel() == null || cred.getModel().isBlank()) {
            throw ApiException.badRequest("凭证未配置模型");
        }

        List<Map<String, Object>> tools = readTools();
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        for (ChatMessage m : req.messages()) {
            if (m == null || m.content() == null || m.content().isBlank()) {
                continue;
            }
            messages.add(Map.of("role", m.role() == null ? "user" : m.role(), "content", m.content()));
        }
        List<ToolTrace> traces = new ArrayList<>();
        for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", cred.getModel());
            body.put("messages", messages);
            body.put("tools", tools);
            body.put("tool_choice", "auto");
            JsonNode resp = call(cred, body);
            JsonNode choices = resp.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw ApiException.badRequest("模型返回异常: " + truncate(resp.toString(), 500));
            }
            JsonNode message = choices.get(0).path("message");
            JsonNode toolCalls = message.path("tool_calls");
            if (toolCalls.isArray() && !toolCalls.isEmpty()) {
                Map<String, Object> assistant = new LinkedHashMap<>();
                assistant.put("role", "assistant");
                assistant.put("content", message.path("content").isNull()
                        ? null : message.path("content").asText());
                assistant.put("tool_calls", objectMapper.convertValue(toolCalls, List.class));
                messages.add(assistant);
                for (JsonNode tc : toolCalls) {
                    String callId = tc.path("id").asText();
                    String name = tc.path("function").path("name").asText();
                    String args = tc.path("function").path("arguments").asText("{}");
                    String result = toolService.execute(name, args);
                    boolean success = result.contains("\\\"success\\\":true") || result.contains("\"success\":true");
                    traces.add(new ToolTrace(name, args, truncate(result, 2000), success));
                    Map<String, Object> toolMessage = new LinkedHashMap<>();
                    toolMessage.put("role", "tool");
                    toolMessage.put("tool_call_id", callId);
                    toolMessage.put("content", result);
                    messages.add(toolMessage);
                }
                continue;
            }
            String content = message.path("content").asText("");
            return new ChatResponse(content.isBlank() ? "（模型没有返回内容）" : content, traces);
        }
        return new ChatResponse("工具调用轮次过多，已停止。请把需求拆小一点再试。", traces);
    }

    private JsonNode call(Credential cred, Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(cred.getSecret());
        try {
            JsonNode resp = rest.postForObject(cred.getEndpoint(),
                    new HttpEntity<>(body, headers), JsonNode.class);
            if (resp == null) {
                throw ApiException.badRequest("模型无响应");
            }
            if (resp.has("error")) {
                throw ApiException.badRequest("模型返回错误: " + resp.path("error").toString());
            }
            return resp;
        } catch (HttpStatusCodeException e) {
            throw ApiException.badRequest("模型调用失败(" + e.getStatusCode().value() + "): "
                    + truncate(e.getResponseBodyAsString(), 800));
        }
    }

    private List<Map<String, Object>> readTools() {
        try {
            return objectMapper.readValue(TOOLS_JSON, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            throw new IllegalStateException("工具定义解析失败", e);
        }
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }
}
