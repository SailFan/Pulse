package com.pulse.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.ApiCollection;
import com.pulse.domain.ApiCollectionItem;
import com.pulse.domain.ApiDefinition;
import com.pulse.domain.ApiRun;
import com.pulse.domain.Environment;
import com.pulse.dto.ApiTestingDtos.AddItemsRequest;
import com.pulse.dto.ApiTestingDtos.ApiCallResult;
import com.pulse.dto.ApiTestingDtos.ApiDefinitionRequest;
import com.pulse.dto.ApiTestingDtos.ApiDefinitionResponse;
import com.pulse.dto.ApiTestingDtos.ApiRunResponse;
import com.pulse.dto.ApiTestingDtos.ApiRunSummary;
import com.pulse.dto.ApiTestingDtos.CollectionDetail;
import com.pulse.dto.ApiTestingDtos.CollectionItemResponse;
import com.pulse.dto.ApiTestingDtos.CollectionRequest;
import com.pulse.dto.ApiTestingDtos.CollectionResponse;
import com.pulse.dto.ApiTestingDtos.RunCollectionRequest;
import com.pulse.repository.ApiCollectionItemRepository;
import com.pulse.repository.ApiCollectionRepository;
import com.pulse.repository.ApiDefinitionRepository;
import com.pulse.repository.ApiRunRepository;
import com.pulse.repository.EnvironmentRepository;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 接口管理 + 用例集合 + 集合运行。 */
@Service
@RequiredArgsConstructor
public class ApiTestingService {

    private final ApiDefinitionRepository definitionRepository;
    private final ApiCollectionRepository collectionRepository;
    private final ApiCollectionItemRepository itemRepository;
    private final ApiRunRepository runRepository;
    private final EnvironmentRepository environmentRepository;
    private final ObjectMapper objectMapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    // ---------------------------------------------------------------- 接口定义

    public List<ApiDefinitionResponse> listDefinitions() {
        return definitionRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toDefinition).toList();
    }

    public ApiDefinitionResponse getDefinition(String id) {
        return toDefinition(findDefinition(id));
    }

    @Transactional
    public ApiDefinitionResponse createDefinition(ApiDefinitionRequest req) {
        Instant now = Instant.now();
        ApiDefinition d = ApiDefinition.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .method(normalizeMethod(req.method()))
                .path(req.path())
                .description(req.description())
                .headers(req.headers())
                .queryParams(req.queryParams())
                .body(req.body())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toDefinition(definitionRepository.save(d));
    }

    @Transactional
    public ApiDefinitionResponse updateDefinition(String id, ApiDefinitionRequest req) {
        ApiDefinition d = findDefinition(id);
        d.setName(req.name());
        d.setMethod(normalizeMethod(req.method()));
        d.setPath(req.path());
        d.setDescription(req.description());
        d.setHeaders(req.headers());
        d.setQueryParams(req.queryParams());
        d.setBody(req.body());
        d.setUpdatedAt(Instant.now());
        return toDefinition(definitionRepository.save(d));
    }

    @Transactional
    public void deleteDefinition(String id) {
        findDefinition(id);
        itemRepository.deleteByApiId(id);
        definitionRepository.deleteById(id);
    }

    // ---------------------------------------------------------------- 用例集合

    public List<CollectionResponse> listCollections() {
        return collectionRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(c -> toCollection(c, (int) itemRepository.countByCollectionId(c.getId())))
                .toList();
    }

    public CollectionDetail getCollection(String id) {
        ApiCollection c = findCollection(id);
        List<CollectionItemResponse> items = itemRepository.findByCollectionIdOrderBySeqAsc(id).stream()
                .map(item -> {
                    ApiDefinition d = definitionRepository.findById(item.getApiId()).orElse(null);
                    return new CollectionItemResponse(item.getId(), item.getApiId(),
                            d == null ? "(已删除)" : d.getName(),
                            d == null ? "-" : d.getMethod(),
                            d == null ? "-" : d.getPath(),
                            item.getSeq());
                })
                .toList();
        return new CollectionDetail(c.getId(), c.getName(), c.getDescription(), items,
                c.getCreatedAt(), c.getUpdatedAt());
    }

    @Transactional
    public CollectionResponse createCollection(CollectionRequest req) {
        Instant now = Instant.now();
        ApiCollection c = collectionRepository.save(ApiCollection.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .createdAt(now)
                .updatedAt(now)
                .build());
        return toCollection(c, 0);
    }

    @Transactional
    public CollectionResponse updateCollection(String id, CollectionRequest req) {
        ApiCollection c = findCollection(id);
        c.setName(req.name());
        c.setDescription(req.description());
        c.setUpdatedAt(Instant.now());
        return toCollection(collectionRepository.save(c), (int) itemRepository.countByCollectionId(id));
    }

    @Transactional
    public void deleteCollection(String id) {
        findCollection(id);
        itemRepository.deleteByCollectionId(id);
        runRepository.deleteByCollectionId(id);
        collectionRepository.deleteById(id);
    }

    @Transactional
    public CollectionDetail addItems(String collectionId, AddItemsRequest req) {
        findCollection(collectionId);
        List<ApiCollectionItem> existing = itemRepository.findByCollectionIdOrderBySeqAsc(collectionId);
        java.util.Set<String> present = new java.util.HashSet<>();
        int seq = 0;
        for (ApiCollectionItem it : existing) {
            present.add(it.getApiId());
            seq = Math.max(seq, it.getSeq() + 1);
        }
        for (String apiId : req.apiIds() == null ? List.<String>of() : req.apiIds()) {
            if (present.contains(apiId)) {
                continue;
            }
            findDefinition(apiId);
            itemRepository.save(ApiCollectionItem.builder()
                    .id(UUID.randomUUID().toString())
                    .collectionId(collectionId)
                    .apiId(apiId)
                    .seq(seq++)
                    .build());
        }
        return getCollection(collectionId);
    }

    @Transactional
    public void removeItem(String collectionId, String itemId) {
        ApiCollectionItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> ApiException.notFound("集合项不存在: " + itemId));
        if (!collectionId.equals(item.getCollectionId())) {
            throw ApiException.badRequest("集合项不属于该集合");
        }
        itemRepository.deleteById(itemId);
    }

    // ---------------------------------------------------------------- 运行

    /** 按顺序运行集合内所有接口，返回并保存结果。环境为空时使用接口自身路径（需绝对地址）。 */
    @Transactional
    public ApiRunResponse runCollection(String collectionId, RunCollectionRequest req) {
        ApiCollection c = findCollection(collectionId);
        List<ApiCollectionItem> items = itemRepository.findByCollectionIdOrderBySeqAsc(collectionId);
        if (items.isEmpty()) {
            throw ApiException.badRequest("集合内暂无接口");
        }
        Environment env = null;
        if (req != null && req.environmentId() != null && !req.environmentId().isBlank()) {
            env = environmentRepository.findById(req.environmentId())
                    .orElseThrow(() -> ApiException.notFound("环境不存在: " + req.environmentId()));
        }
        String baseUrl = env == null ? "" : env.getBaseUrl();
        long start = System.currentTimeMillis();
        List<ApiCallResult> results = new ArrayList<>();
        for (ApiCollectionItem item : items) {
            ApiDefinition d = definitionRepository.findById(item.getApiId()).orElse(null);
            if (d == null) {
                results.add(new ApiCallResult("(已删除)", "-", "-", null, 0, false,
                        "接口定义已被删除", null));
                continue;
            }
            results.add(execute(baseUrl, env == null ? null : env.getHeaders(), d));
        }
        long duration = System.currentTimeMillis() - start;
        long passed = results.stream().filter(ApiCallResult::passed).count();
        int failed = results.size() - (int) passed;
        Instant now = Instant.now();
        ApiRun run = ApiRun.builder()
                .id(UUID.randomUUID().toString())
                .collectionId(c.getId())
                .collectionName(c.getName())
                .environmentId(env == null ? null : env.getId())
                .status(failed == 0 ? "SUCCESS" : "FAILED")
                .total(results.size())
                .passed((int) passed)
                .failed(failed)
                .durationMs(duration)
                .resultsJson(writeJson(results))
                .createdAt(now)
                .build();
        runRepository.save(run);
        return new ApiRunResponse(run.getId(), run.getCollectionId(), run.getCollectionName(),
                run.getEnvironmentId(), run.getStatus(), run.getTotal(), run.getPassed(),
                run.getFailed(), run.getDurationMs(), results, now);
    }

    public List<ApiRunSummary> listRuns(String collectionId) {
        List<ApiRun> runs = (collectionId == null || collectionId.isBlank())
                ? runRepository.findTop50ByOrderByCreatedAtDesc()
                : runRepository.findTop50ByCollectionIdOrderByCreatedAtDesc(collectionId);
        return runs.stream().map(r -> new ApiRunSummary(r.getId(), r.getCollectionId(),
                r.getCollectionName(), r.getEnvironmentId(), r.getStatus(),
                nz(r.getTotal()), nz(r.getPassed()), nz(r.getFailed()),
                r.getDurationMs() == null ? 0 : r.getDurationMs(), r.getCreatedAt())).toList();
    }

    /** 集合是否可执行（供测试计划执行前校验）。 */
    public boolean existsCollection(String id) {
        return collectionRepository.existsById(id);
    }

    /** 单接口调试（不落库）。 */
    public ApiCallResult debug(String apiId, String environmentId) {
        ApiDefinition d = findDefinition(apiId);
        Environment env = environmentId == null || environmentId.isBlank() ? null
                : environmentRepository.findById(environmentId).orElse(null);
        return execute(env == null ? "" : env.getBaseUrl(), env == null ? null : env.getHeaders(), d);
    }

    // ---------------------------------------------------------------- 内部

    private ApiCallResult execute(String baseUrl, String envHeaders, ApiDefinition d) {
        long start = System.currentTimeMillis();
        String method = normalizeMethod(d.getMethod());
        try {
            String url = buildUrl(baseUrl, d.getPath(), d.getQueryParams());
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(20));
            Map<String, String> headers = mergeHeaders(envHeaders, d.getHeaders());
            boolean hasBody = d.getBody() != null && !d.getBody().isBlank()
                    && !"GET".equals(method) && !"HEAD".equals(method);
            headers.forEach(builder::header);
            if (hasBody && headers.keySet().stream().noneMatch(k -> k.equalsIgnoreCase("Content-Type"))) {
                builder.header("Content-Type", "application/json");
            }
            HttpRequest.BodyPublisher publisher = hasBody
                    ? HttpRequest.BodyPublishers.ofString(d.getBody(), StandardCharsets.UTF_8)
                    : HttpRequest.BodyPublishers.noBody();
            builder.method(method, publisher);
            HttpResponse<String> resp = http.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int duration = (int) (System.currentTimeMillis() - start);
            boolean ok = resp.statusCode() >= 200 && resp.statusCode() < 300;
            String snippet = resp.body() == null ? "" : resp.body();
            if (snippet.length() > 800) {
                snippet = snippet.substring(0, 800) + "...";
            }
            return new ApiCallResult(d.getName(), method, d.getPath(), resp.statusCode(), duration,
                    ok, ok ? null : ("HTTP " + resp.statusCode()), snippet);
        } catch (Exception e) {
            int duration = (int) (System.currentTimeMillis() - start);
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return new ApiCallResult(d.getName(), method, d.getPath(), null, duration, false,
                    "请求失败: " + msg, null);
        }
    }

    private String buildUrl(String baseUrl, String path, String queryJson) {
        String url;
        if (path != null && (path.startsWith("http://") || path.startsWith("https://"))) {
            url = path;
        } else {
            String base = baseUrl == null ? "" : baseUrl.trim();
            if (base.endsWith("/")) {
                base = base.substring(0, base.length() - 1);
            }
            url = base + (path == null || path.startsWith("/") ? "" : "/") + (path == null ? "" : path);
        }
        if (url.isBlank()) {
            throw ApiException.badRequest("接口路径为空");
        }
        Map<String, String> query = parseFlatJson(queryJson);
        if (!query.isEmpty()) {
            StringBuilder sb = new StringBuilder(url.contains("?") ? "&" : "?");
            boolean first = true;
            for (Map.Entry<String, String> e : query.entrySet()) {
                if (!first) {
                    sb.append('&');
                }
                first = false;
                sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8))
                        .append('=')
                        .append(URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
            }
            url += sb;
        }
        return url;
    }

    private Map<String, String> mergeHeaders(String envHeaders, String apiHeaders) {
        Map<String, String> merged = new LinkedHashMap<>(parseFlatJson(envHeaders));
        parseFlatJson(apiHeaders).forEach((k, v) -> {
            merged.keySet().removeIf(existing -> existing.equalsIgnoreCase(k));
            merged.put(k, v);
        });
        return merged;
    }

    private Map<String, String> parseFlatJson(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null || json.isBlank()) {
            return map;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node.isObject()) {
                node.fields().forEachRemaining(e -> map.put(e.getKey(), e.getValue().asText()));
            }
        } catch (Exception ignored) {
            // JSON 非法时忽略，执行时按无参数处理
        }
        return map;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static String normalizeMethod(String method) {
        return method == null || method.isBlank() ? "GET" : method.trim().toUpperCase();
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private ApiDefinition findDefinition(String id) {
        return definitionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("接口不存在: " + id));
    }

    private ApiCollection findCollection(String id) {
        return collectionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("用例集合不存在: " + id));
    }

    private ApiDefinitionResponse toDefinition(ApiDefinition d) {
        return new ApiDefinitionResponse(d.getId(), d.getName(), d.getMethod(), d.getPath(),
                d.getDescription(), d.getHeaders(), d.getQueryParams(), d.getBody(),
                d.getCreatedAt(), d.getUpdatedAt());
    }

    private CollectionResponse toCollection(ApiCollection c, int itemCount) {
        return new CollectionResponse(c.getId(), c.getName(), c.getDescription(), itemCount,
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
