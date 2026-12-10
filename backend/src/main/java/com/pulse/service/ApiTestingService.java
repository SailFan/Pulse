package com.pulse.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.ApiCollection;
import com.pulse.domain.ApiCollectionItem;
import com.pulse.domain.ApiDefinition;
import com.pulse.domain.ApiDirectory;
import com.pulse.domain.ApiRun;
import com.pulse.domain.ApiService;
import com.pulse.domain.ApiServiceEnv;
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
import com.pulse.dto.ApiTestingDtos.DirectoryRequest;
import com.pulse.dto.ApiTestingDtos.DirectoryResponse;
import com.pulse.dto.ApiTestingDtos.ImportRequest;
import com.pulse.dto.ApiTestingDtos.ImportResult;
import com.pulse.dto.ApiTestingDtos.RunCollectionRequest;
import com.pulse.dto.ApiTestingDtos.ServiceEnvRequest;
import com.pulse.dto.ApiTestingDtos.ServiceEnvResponse;
import com.pulse.dto.ApiTestingDtos.ServiceRequest;
import com.pulse.dto.ApiTestingDtos.ServiceResponse;
import com.pulse.repository.ApiCollectionItemRepository;
import com.pulse.repository.ApiCollectionRepository;
import com.pulse.repository.ApiDefinitionRepository;
import com.pulse.repository.ApiDirectoryRepository;
import com.pulse.repository.ApiRunRepository;
import com.pulse.repository.ApiServiceEnvRepository;
import com.pulse.repository.ApiServiceRepository;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** 接口管理 + 用例集合 + 集合运行（含前置脚本与环境变量）。 */
@Service
@RequiredArgsConstructor
public class ApiTestingService {

    private final ApiDefinitionRepository definitionRepository;
    private final ApiCollectionRepository collectionRepository;
    private final ApiCollectionItemRepository itemRepository;
    private final ApiRunRepository runRepository;
    private final ApiServiceRepository serviceRepository;
    private final ApiDirectoryRepository directoryRepository;
    private final ApiServiceEnvRepository serviceEnvRepository;
    private final EnvironmentRepository environmentRepository;
    private final ObjectMapper objectMapper;

    /** 每次运行使用独立 Cookie 会话，避免集合之间串会话。 */
    private HttpClient newSessionClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .cookieHandler(new java.net.CookieManager())
                .build();
    }

    private static final Pattern VAR_PATTERN = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.-]+)\\s*}}");

    /** 脚本执行超时（毫秒）。 */
    private static final long SCRIPT_TIMEOUT_MS = 3_000;
    private static final ThreadLocal<Long> SCRIPT_DEADLINE = new ThreadLocal<>();

    /** 限制脚本只能使用 JS 标准库，禁止访问 Java 类；并限制执行指令数用于超时。 */
    private static final ContextFactory SCRIPT_FACTORY = new ContextFactory() {
        @Override
        protected Context makeContext() {
            Context cx = super.makeContext();
            cx.setInstructionObserverThreshold(10_000);
            cx.setGenerateObserverCount(true);
            return cx;
        }

        @Override
        protected void observeInstructionCount(Context cx, int instructionCount) {
            Long deadline = SCRIPT_DEADLINE.get();
            if (deadline != null && System.currentTimeMillis() > deadline) {
                throw new Error("脚本执行超时（超过 " + SCRIPT_TIMEOUT_MS + "ms）");
            }
        }
    };

    /** 自动归类时跳过的通用路径段。 */
    private static final java.util.Set<String> GENERIC_SEGMENTS = java.util.Set.of(
            "api", "apis", "rest", "internal", "open", "public", "v1", "v2", "v3", "v4", "v5",
            "v6", "v7", "v8", "v9");

    /** 前置脚本可用的最小 Postman 兼容 API。 */
    private static final String SCRIPT_PRELUDE = String.join("\n",            "var pm = {",
            "  environment: {",
            "    set: function (k, v) { __vars[String(k)] = (v === undefined || v === null) ? '' : String(v); },",
            "    get: function (k) { var v = __vars.get(String(k)); return v === null ? undefined : String(v); },",
            "    unset: function (k) { delete __vars[String(k)]; },",
            "    has: function (k) { return Object.prototype.hasOwnProperty.call(__vars, String(k)); }",
            "  },",
            "  variables: {",
            "    set: function (k, v) { __vars[String(k)] = (v === undefined || v === null) ? '' : String(v); },",
            "    get: function (k) { var v = __vars[String(k)]; return v === undefined ? undefined : String(v); }",
            "  }",
            "};",
            "var postman = {",
            "  setEnvironmentVariable: function (k, v) { pm.environment.set(k, v); },",
            "  getEnvironmentVariable: function (k) { return pm.environment.get(k); },",
            "  clearEnvironmentVariable: function (k) { pm.environment.unset(k); }",
            "};",
            "var console = { log: function () {}, info: function () {}, warn: function () {}, error: function () {} };",
            "");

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
        ServiceBinding binding = resolveBinding(req.serviceId(), req.directoryId(), req.path());
        ApiDefinition d = ApiDefinition.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .method(normalizeMethod(req.method()))
                .path(req.path())
                .serviceId(binding.serviceId())
                .directoryId(binding.directoryId())
                .description(req.description())
                .headers(req.headers())
                .queryParams(req.queryParams())
                .body(req.body())
                .preRequestScript(req.preRequestScript())
                .responseExtractors(req.responseExtractors())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toDefinition(definitionRepository.save(d));
    }

    @Transactional
    public ApiDefinitionResponse updateDefinition(String id, ApiDefinitionRequest req) {
        ApiDefinition d = findDefinition(id);
        ServiceBinding binding = resolveBinding(req.serviceId(), req.directoryId(), req.path());
        d.setName(req.name());
        d.setMethod(normalizeMethod(req.method()));
        d.setPath(req.path());
        d.setServiceId(binding.serviceId());
        d.setDirectoryId(binding.directoryId());
        d.setDescription(req.description());
        d.setHeaders(req.headers());
        d.setQueryParams(req.queryParams());
        d.setBody(req.body());
        d.setPreRequestScript(req.preRequestScript());
        d.setResponseExtractors(req.responseExtractors());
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
        List<ApiRun> recentRuns = runRepository.findTop50ByCollectionIdOrderByCreatedAtDesc(id);
        ApiRun lastRun = recentRuns.isEmpty() ? null : recentRuns.get(0);
        Map<String, String> variables = lastRun == null
                ? new LinkedHashMap<>() : parseFlatJson(lastRun.getVariablesJson());
        return new CollectionDetail(c.getId(), c.getName(), c.getDescription(), items,
                variables, lastRun == null ? null : lastRun.getCreatedAt(),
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

    /** 按顺序运行集合内所有接口；变量在本次运行内共享，默认不污染环境（ENV 作用域的提取除外）。 */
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
        Map<String, String> vars = env == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(parseFlatJson(env.getVariables()));
        Map<String, String> envPersist = new LinkedHashMap<>();
        long start = System.currentTimeMillis();
        List<ApiCallResult> results = new ArrayList<>();
        HttpClient session = newSessionClient();
        for (ApiCollectionItem item : items) {
            ApiDefinition d = definitionRepository.findById(item.getApiId()).orElse(null);
            if (d == null) {
                results.add(new ApiCallResult("(已删除)", "-", "-", null, 0, false,
                        "接口定义已被删除", null, new LinkedHashMap<>(), new LinkedHashMap<>(vars), List.of()));
                continue;
            }
            results.add(execute(session, resolveBaseUrl(env, d, baseUrl),
                    resolveHeaders(env, d), d, vars, envPersist));
        }
        persistEnvVars(env, envPersist);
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
                .variablesJson(writeJson(vars))
                .createdAt(now)
                .build();
        runRepository.save(run);
        return new ApiRunResponse(run.getId(), run.getCollectionId(), run.getCollectionName(),
                run.getEnvironmentId(), run.getStatus(), run.getTotal(), run.getPassed(),
                run.getFailed(), run.getDurationMs(), results, vars, now);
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

    // ---------------------------------------------------------------- 服务 / 目录 / 服务环境配置

    public List<ServiceResponse> listServices() {
        return serviceRepository.findAllByOrderByCreatedAtAsc().stream()
                .map(s -> new ServiceResponse(s.getId(), s.getName(), s.getCode(), s.getDescription(),
                        s.getOwner(), (int) definitionRepository.countByServiceId(s.getId()),
                        directoryRepository.findByServiceIdOrderBySortAsc(s.getId()).size(),
                        s.getCreatedAt(), s.getUpdatedAt()))
                .toList();
    }

    @Transactional
    public ServiceResponse createService(ServiceRequest req) {
        Instant now = Instant.now();
        ApiService s = serviceRepository.save(ApiService.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .code(req.code())
                .description(req.description())
                .owner(req.owner())
                .createdAt(now)
                .updatedAt(now)
                .build());
        return toService(s);
    }

    @Transactional
    public ServiceResponse updateService(String id, ServiceRequest req) {
        ApiService s = findService(id);
        s.setName(req.name());
        s.setCode(req.code());
        s.setDescription(req.description());
        s.setOwner(req.owner());
        s.setUpdatedAt(Instant.now());
        return toService(serviceRepository.save(s));
    }

    @Transactional
    public void deleteService(String id) {
        findService(id);
        if (definitionRepository.countByServiceId(id) > 0) {
            throw ApiException.badRequest("服务下还有接口，请先移动或删除后再删服务");
        }
        directoryRepository.deleteByServiceId(id);
        serviceEnvRepository.deleteByServiceId(id);
        serviceRepository.deleteById(id);
    }

    public List<DirectoryResponse> listDirectories(String serviceId) {
        findService(serviceId);
        return directoryRepository.findByServiceIdOrderBySortAsc(serviceId).stream()
                .map(d -> new DirectoryResponse(d.getId(), d.getServiceId(), d.getName(),
                        (int) definitionRepository.countByDirectoryId(d.getId())))
                .toList();
    }

    @Transactional
    public DirectoryResponse createDirectory(String serviceId, DirectoryRequest req) {
        findService(serviceId);
        String name = req.name().trim();
        if (directoryRepository.findByServiceIdAndName(serviceId, name).isPresent()) {
            throw ApiException.badRequest("目录已存在: " + name);
        }
        ApiDirectory d = directoryRepository.save(ApiDirectory.builder()
                .id(UUID.randomUUID().toString())
                .serviceId(serviceId)
                .name(name)
                .sort(directoryRepository.findByServiceIdOrderBySortAsc(serviceId).size())
                .build());
        return new DirectoryResponse(d.getId(), d.getServiceId(), d.getName(), 0);
    }

    @Transactional
    public DirectoryResponse updateDirectory(String id, DirectoryRequest req) {
        ApiDirectory d = directoryRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("目录不存在: " + id));
        d.setName(req.name().trim());
        directoryRepository.save(d);
        return new DirectoryResponse(d.getId(), d.getServiceId(), d.getName(),
                (int) definitionRepository.countByDirectoryId(d.getId()));
    }

    @Transactional
    public void deleteDirectory(String id) {
        ApiDirectory d = directoryRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("目录不存在: " + id));
        for (ApiDefinition api : definitionRepository.findByDirectoryId(id)) {
            api.setDirectoryId(null);
            definitionRepository.save(api);
        }
        directoryRepository.delete(d);
    }

    public List<ServiceEnvResponse> listServiceEnvs(String serviceId) {
        findService(serviceId);
        return serviceEnvRepository.findByServiceId(serviceId).stream()
                .map(se -> {
                    String envName = environmentRepository.findById(se.getEnvironmentId())
                            .map(Environment::getName).orElse(se.getEnvironmentId());
                    return new ServiceEnvResponse(se.getId(), se.getServiceId(), se.getEnvironmentId(),
                            envName, se.getBaseUrl(), se.getHeaders(), se.getUpdatedAt());
                })
                .toList();
    }

    @Transactional
    public ServiceEnvResponse upsertServiceEnv(String serviceId, ServiceEnvRequest req) {
        findService(serviceId);
        Environment env = environmentRepository.findById(req.environmentId())
                .orElseThrow(() -> ApiException.badRequest("环境不存在: " + req.environmentId()));
        ApiServiceEnv se = serviceEnvRepository
                .findByServiceIdAndEnvironmentId(serviceId, req.environmentId())
                .orElseGet(() -> ApiServiceEnv.builder()
                        .id(UUID.randomUUID().toString())
                        .serviceId(serviceId)
                        .environmentId(req.environmentId())
                        .build());
        se.setBaseUrl(req.baseUrl());
        se.setHeaders(req.headers());
        se.setUpdatedAt(Instant.now());
        se = serviceEnvRepository.save(se);
        return new ServiceEnvResponse(se.getId(), se.getServiceId(), se.getEnvironmentId(),
                env.getName(), se.getBaseUrl(), se.getHeaders(), se.getUpdatedAt());
    }

    @Transactional
    public void deleteServiceEnv(String id) {
        serviceEnvRepository.deleteById(id);
    }

    private ApiService findService(String id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("服务不存在: " + id));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asList(Object value) {
        if (value instanceof List<?> list) {
            return (List<Object>) list;
        }
        return List.of();
    }

    private static String str(Object value, String defaultValue) {
        return value == null ? defaultValue : String.valueOf(value);
    }

    private ServiceResponse toService(ApiService s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getCode(), s.getDescription(), s.getOwner(),
                (int) definitionRepository.countByServiceId(s.getId()),
                directoryRepository.findByServiceIdOrderBySortAsc(s.getId()).size(),
                s.getCreatedAt(), s.getUpdatedAt());
    }

    /** 单接口调试：变量只在本次调试内有效；ENV 作用域的提取会写回环境。 */
    public ApiCallResult debug(String apiId, String environmentId) {
        ApiDefinition d = findDefinition(apiId);
        Environment env = environmentId == null || environmentId.isBlank() ? null
                : environmentRepository.findById(environmentId).orElse(null);
        Map<String, String> vars = env == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(parseFlatJson(env.getVariables()));
        Map<String, String> envPersist = new LinkedHashMap<>();
        ApiCallResult result = execute(newSessionClient(),
                resolveBaseUrl(env, d, env == null ? "" : env.getBaseUrl()),
                resolveHeaders(env, d), d, vars, envPersist);
        persistEnvVars(env, envPersist);
        return result;
    }

    // ---------------------------------------------------------------- 导入（Postman / OpenAPI 3 / Swagger 2）

    @Transactional
    public ImportResult importApis(ImportRequest req) {
        if (req == null || req.content() == null || req.content().isBlank()) {
            throw ApiException.badRequest("导入内容为空");
        }
        Map<String, Object> root = asMap(parseDocument(req.content()));
        if (root == null) {
            throw ApiException.badRequest("无法解析文件内容（支持 Postman Collection、OpenAPI 3、Swagger 2 的 JSON/YAML）");
        }
        String format = detectFormat(root);
        ApiService service = resolveImportService(req, root, format);
        if (req.environmentId() != null && !req.environmentId().isBlank()) {
            environmentRepository.findById(req.environmentId())
                    .orElseThrow(() -> ApiException.badRequest("环境不存在: " + req.environmentId()));
        }
        Importer importer = new Importer(service, req.environmentId());
        try {
            switch (format) {
                case "POSTMAN" -> importPostman(root, importer);
                case "OPENAPI3", "SWAGGER2" -> importOpenApi(root, format, importer);
                default -> throw ApiException.badRequest("无法识别的文件格式");
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            importer.errors.add("解析失败: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        return new ImportResult(format, service.getId(), service.getName(), importer.total,
                importer.imported, importer.skipped, importer.createdDirs.size(), importer.errors);
    }

    private Object parseDocument(String content) {
        String text = content.trim();
        try {
            return objectMapper.readValue(text, Object.class);
        } catch (Exception ignored) {
            // 不是 JSON，按 YAML 解析
        }
        try {
            LoaderOptions options = new LoaderOptions();
            return new Yaml(new SafeConstructor(options)).load(text);
        } catch (Exception e) {
            throw ApiException.badRequest("文件既不是合法 JSON 也不是合法 YAML");
        }
    }

    private static String detectFormat(Map<String, Object> root) {
        if (root.containsKey("openapi")) {
            return "OPENAPI3";
        }
        if (root.containsKey("swagger")) {
            return "SWAGGER2";
        }
        if (root.containsKey("item") && root.containsKey("info")) {
            return "POSTMAN";
        }
        throw ApiException.badRequest("无法识别格式：支持 Postman Collection、OpenAPI 3、Swagger 2");
    }

    private ApiService resolveImportService(ImportRequest req, Map<String, Object> root, String format) {
        if (req.serviceId() != null && !req.serviceId().isBlank()) {
            return findService(req.serviceId());
        }
        Map<String, Object> info = asMap(root.get("info"));
        String name = info == null ? null : str(info.get("name"), str(info.get("title"), null));
        if (name == null || name.isBlank()) {
            name = "导入服务-" + java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                    .format(java.time.LocalDateTime.now());
        }
        String trimmed = name.trim();
        // 同名服务已存在则复用，避免重复导入时不断新建服务
        java.util.Optional<ApiService> existing = serviceRepository.findAllByOrderByCreatedAtAsc().stream()
                .filter(s -> s.getName() != null && s.getName().equalsIgnoreCase(trimmed))
                .findFirst();
        if (existing.isPresent()) {
            return existing.get();
        }
        Instant now = Instant.now();
        return serviceRepository.save(ApiService.builder()
                .id(UUID.randomUUID().toString())
                .name(trimmed)
                .description("从 " + format + " 导入")
                .createdAt(now)
                .updatedAt(now)
                .build());
    }

    // ---------------- Postman Collection

    private void importPostman(Map<String, Object> root, Importer importer) {
        // 集合变量里的 baseUrl（如 {{baseUrl}}）可作为服务在该环境的 baseUrl
        Object variables = root.get("variable");
        for (Object v : asList(variables)) {
            Map<String, Object> var = asMap(v);
            if (var == null) {
                continue;
            }
            String key = str(var.get("key"), "");
            if (key.equalsIgnoreCase("baseUrl") || key.equalsIgnoreCase("base_url")) {
                importer.applyBaseUrl(str(var.get("value"), null));
            }
        }
        walkPostmanItems(asList(root.get("item")), importer, null);
    }

    private void walkPostmanItems(List<Object> items, Importer importer, String folderName) {
        for (Object rawItem : items) {
            Map<String, Object> item = asMap(rawItem);
            if (item == null) {
                continue;
            }
            List<Object> children = asList(item.get("item"));
            if (!children.isEmpty()) {
                walkPostmanItems(children, importer, str(item.get("name"), folderName));
                continue;
            }
            Object requestObj = item.get("request");
            if (requestObj == null) {
                continue;
            }
            importer.total++;
            try {
                Map<String, Object> request = asMap(requestObj);
                if (request == null) {
                    importer.skipped++;
                    continue;
                }
                String method = normalizeMethod(str(request.get("method"), "GET"));
                String[] pathAndQuery = postmanUrl(request.get("url"));
                String directoryId = importer.directoryId(folderName);
                Map<String, String> headers = postmanHeaders(request.get("header"));
                String body = postmanBody(request.get("body"));
                String script = postmanScript(item.get("event"));
                importer.save(str(item.get("name"), method + " " + pathAndQuery[0]), method,
                        pathAndQuery[0], directoryId, headers, pathAndQuery[1], body, script);
            } catch (Exception e) {
                importer.errors.add("请求导入失败: " + e.getMessage());
            }
        }
    }

    /** 解析 Postman url：返回 [path, queryJson]。 */
    private String[] postmanUrl(Object urlObj) {
        String raw = null;
        List<Object> queryList = null;
        if (urlObj instanceof String s) {
            raw = s;
        } else {
            Map<String, Object> url = asMap(urlObj);
            if (url != null) {
                raw = str(url.get("raw"), null);
                queryList = asList(url.get("query"));
                if (raw == null) {
                    List<Object> segments = asList(url.get("path"));
                    if (!segments.isEmpty()) {
                        raw = "/" + String.join("/", segments.stream().map(String::valueOf).toList());
                    }
                }
            }
        }
        if (raw == null) {
            raw = "/";
        }
        raw = raw.trim().replaceFirst("^\\{\\{[^}]+}}", "").trim();
        String path = raw;
        String rawQuery = null;
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            try {
                URI uri = URI.create(raw);
                path = uri.getPath() == null ? "/" : uri.getPath();
                rawQuery = uri.getRawQuery();
            } catch (Exception ignored) {
                path = raw;
            }
        } else {
            int q = raw.indexOf('?');
            if (q >= 0) {
                path = raw.substring(0, q);
                rawQuery = raw.substring(q + 1);
            }
        }
        Map<String, String> query = new LinkedHashMap<>();
        for (Object q : queryList == null ? List.of() : queryList) {
            Map<String, Object> qm = asMap(q);
            if (qm == null || Boolean.TRUE.equals(qm.get("disabled"))) {
                continue;
            }
            query.put(str(qm.get("key"), ""), str(qm.get("value"), ""));
        }
        if (query.isEmpty() && rawQuery != null && !rawQuery.isBlank()) {
            for (String pair : rawQuery.split("&")) {
                if (pair.isBlank()) {
                    continue;
                }
                int eq = pair.indexOf('=');
                query.put(eq < 0 ? pair : pair.substring(0, eq), eq < 0 ? "" : pair.substring(eq + 1));
            }
        }
        if (path.isBlank()) {
            path = "/";
        }
        if (!path.startsWith("/") && !path.startsWith("http")) {
            path = "/" + path;
        }
        return new String[]{path, query.isEmpty() ? null : writeJson(query)};
    }

    private Map<String, String> postmanHeaders(Object headerObj) {
        Map<String, String> headers = new LinkedHashMap<>();
        for (Object h : asList(headerObj)) {
            Map<String, Object> hm = asMap(h);
            if (hm == null || Boolean.TRUE.equals(hm.get("disabled"))) {
                continue;
            }
            String key = str(hm.get("key"), "");
            if (!key.isBlank()) {
                headers.put(key, str(hm.get("value"), ""));
            }
        }
        return headers;
    }

    private String postmanBody(Object bodyObj) {
        Map<String, Object> body = asMap(bodyObj);
        if (body == null) {
            return null;
        }
        String raw = str(body.get("raw"), null);
        if (raw != null && !raw.isBlank()) {
            return raw;
        }
        String mode = str(body.get("mode"), "");
        if ("urlencoded".equals(mode) || "formdata".equals(mode)) {
            List<String> parts = new ArrayList<>();
            for (Object entry : asList(body.get(mode))) {
                Map<String, Object> kv = asMap(entry);
                if (kv == null || Boolean.TRUE.equals(kv.get("disabled"))) {
                    continue;
                }
                parts.add(str(kv.get("key"), "") + "=" + str(kv.get("value"), ""));
            }
            return parts.isEmpty() ? null : String.join("&", parts);
        }
        return null;
    }

    private String postmanScript(Object eventObj) {
        for (Object e : asList(eventObj)) {
            Map<String, Object> event = asMap(e);
            if (event == null || !"prerequest".equals(str(event.get("listen"), ""))) {
                continue;
            }
            Map<String, Object> script = asMap(event.get("script"));
            if (script == null) {
                continue;
            }
            List<String> lines = new ArrayList<>();
            for (Object line : asList(script.get("exec"))) {
                lines.add(String.valueOf(line));
            }
            return lines.isEmpty() ? null : String.join("\n", lines);
        }
        return null;
    }

    // ---------------- OpenAPI 3 / Swagger 2

    private void importOpenApi(Map<String, Object> root, String format, Importer importer) {
        importer.applyBaseUrl(openApiBaseUrl(root, format));
        Map<String, Object> paths = asMap(root.get("paths"));
        if (paths == null) {
            throw ApiException.badRequest("文件中没有 paths 定义");
        }
        for (Map.Entry<String, Object> entry : paths.entrySet()) {
            String path = entry.getKey();
            Map<String, Object> pathItem = asMap(entry.getValue());
            if (pathItem == null) {
                continue;
            }
            List<Object> commonParams = asList(pathItem.get("parameters"));
            for (String method : List.of("get", "post", "put", "patch", "delete", "head", "options")) {
                Map<String, Object> op = asMap(pathItem.get(method));
                if (op == null) {
                    continue;
                }
                importer.total++;
                try {
                    List<Object> params = new ArrayList<>(commonParams);
                    params.addAll(asList(op.get("parameters")));
                    Map<String, String> query = new LinkedHashMap<>();
                    Map<String, String> headers = new LinkedHashMap<>();
                    for (Object p : params) {
                        Map<String, Object> param = asMap(p);
                        if (param == null) {
                            continue;
                        }
                        String in = str(param.get("in"), "");
                        String name = str(param.get("name"), "");
                        if (name.isBlank()) {
                            continue;
                        }
                        if ("query".equals(in)) {
                            query.put(name, paramValue(param));
                        } else if ("header".equals(in)) {
                            headers.put(name, paramValue(param));
                        }
                    }
                    String body = openApiBody(op, format, root);
                    if (body != null) {
                        headers.putIfAbsent("Content-Type", "application/json");
                    }
                    String tag = firstTag(op);
                    String name = str(op.get("summary"), str(op.get("operationId"), method.toUpperCase() + " " + path));
                    importer.save(name, method.toUpperCase(), path, importer.directoryId(tag),
                            headers, query.isEmpty() ? null : writeJson(query), body, null);
                } catch (Exception e) {
                    importer.errors.add(method.toUpperCase() + " " + path + " 导入失败: " + e.getMessage());
                }
            }
        }
    }

    private String openApiBaseUrl(Map<String, Object> root, String format) {
        if ("OPENAPI3".equals(format)) {
            for (Object s : asList(root.get("servers"))) {
                Map<String, Object> server = asMap(s);
                if (server != null) {
                    String url = str(server.get("url"), null);
                    if (url != null && !url.isBlank()) {
                        return url;
                    }
                }
            }
            return null;
        }
        String host = str(root.get("host"), null);
        if (host == null || host.isBlank()) {
            return null;
        }
        String scheme = "http";
        List<Object> schemes = asList(root.get("schemes"));
        if (!schemes.isEmpty()) {
            scheme = String.valueOf(schemes.get(0));
        }
        String basePath = str(root.get("basePath"), "");
        return scheme + "://" + host + (basePath == null ? "" : basePath);
    }

    private String openApiBody(Map<String, Object> op, String format, Map<String, Object> root) {
        if ("OPENAPI3".equals(format)) {
            Map<String, Object> requestBody = asMap(op.get("requestBody"));
            if (requestBody == null) {
                return null;
            }
            Map<String, Object> content = asMap(requestBody.get("content"));
            if (content == null) {
                return null;
            }
            Map<String, Object> json = asMap(content.get("application/json"));
            if (json == null) {
                return null;
            }
            Object example = json.get("example");
            if (example != null) {
                return writeJson(example);
            }
            return sampleFromSchema(asMap(json.get("schema")), root, 0);
        }
        for (Object p : asList(op.get("parameters"))) {
            Map<String, Object> param = asMap(p);
            if (param != null && "body".equals(str(param.get("in"), ""))) {
                Object example = param.get("x-example");
                if (example != null) {
                    return writeJson(example);
                }
                return sampleFromSchema(asMap(param.get("schema")), root, 0);
            }
        }
        return null;
    }

    private String paramValue(Map<String, Object> param) {
        if (param.get("example") != null) {
            return String.valueOf(param.get("example"));
        }
        if (param.get("default") != null) {
            return String.valueOf(param.get("default"));
        }
        Map<String, Object> schema = asMap(param.get("schema"));
        if (schema != null) {
            if (schema.get("example") != null) {
                return String.valueOf(schema.get("example"));
            }
            if (schema.get("default") != null) {
                return String.valueOf(schema.get("default"));
            }
            List<Object> enums = asList(schema.get("enum"));
            if (!enums.isEmpty()) {
                return String.valueOf(enums.get(0));
            }
            return typePlaceholder(str(schema.get("type"), "string"));
        }
        return typePlaceholder(str(param.get("type"), "string"));
    }

    private String sampleFromSchema(Map<String, Object> schema, Map<String, Object> root, int depth) {
        if (schema == null || depth > 3) {
            return null;
        }
        String ref = str(schema.get("$ref"), null);
        if (ref != null && ref.startsWith("#/")) {
            Map<String, Object> resolved = resolveRef(root, ref);
            return sampleFromSchema(resolved, root, depth + 1);
        }
        if (schema.get("example") != null) {
            return writeJson(schema.get("example"));
        }
        String type = str(schema.get("type"), "object");
        if ("object".equals(type)) {
            Map<String, Object> result = new LinkedHashMap<>();
            Map<String, Object> properties = asMap(schema.get("properties"));
            if (properties != null) {
                for (Map.Entry<String, Object> e : properties.entrySet()) {
                    Map<String, Object> prop = asMap(e.getValue());
                    Object sample = sampleValue(prop, root, depth + 1);
                    if (sample != null) {
                        result.put(e.getKey(), sample);
                    }
                }
            }
            return writeJson(result);
        }
        Object value = sampleValue(schema, root, depth + 1);
        return value == null ? null : writeJson(value);
    }

    private Object sampleValue(Map<String, Object> schema, Map<String, Object> root, int depth) {
        if (schema == null || depth > 3) {
            return null;
        }
        if (schema.get("example") != null) {
            return schema.get("example");
        }
        if (schema.get("default") != null) {
            return schema.get("default");
        }
        List<Object> enums = asList(schema.get("enum"));
        if (!enums.isEmpty()) {
            return enums.get(0);
        }
        String ref = str(schema.get("$ref"), null);
        if (ref != null && ref.startsWith("#/")) {
            Map<String, Object> resolved = resolveRef(root, ref);
            return sampleValue(resolved, root, depth + 1);
        }
        String type = str(schema.get("type"), "object");
        return switch (type) {
            case "object" -> {
                Map<String, Object> obj = new LinkedHashMap<>();
                Map<String, Object> properties = asMap(schema.get("properties"));
                if (properties != null) {
                    for (Map.Entry<String, Object> e : properties.entrySet()) {
                        Object v = sampleValue(asMap(e.getValue()), root, depth + 1);
                        if (v != null) {
                            obj.put(e.getKey(), v);
                        }
                    }
                }
                yield obj;
            }
            case "array" -> List.of();
            case "integer" -> 0;
            case "number" -> 0;
            case "boolean" -> true;
            default -> "string";
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> resolveRef(Map<String, Object> root, String ref) {
        Object current = root;
        for (String part : ref.substring(2).split("/")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = ((Map<String, Object>) map).get(part);
        }
        return asMap(current);
    }

    private static String firstTag(Map<String, Object> op) {
        for (Object t : asList(op.get("tags"))) {
            String tag = String.valueOf(t);
            if (!tag.isBlank()) {
                return tag;
            }
        }
        return null;
    }

    private static String typePlaceholder(String type) {
        return switch (type) {
            case "integer", "number" -> "0";
            case "boolean" -> "true";
            default -> "string";
        };
    }

    private final class Importer {
        private final ApiService service;
        private final String environmentId;
        private final Map<String, String> directoryCache = new LinkedHashMap<>();
        private final java.util.Set<String> createdDirs = new java.util.LinkedHashSet<>();
        private final List<String> errors = new ArrayList<>();
        private int total;
        private int imported;
        private int skipped;

        private Importer(ApiService service, String environmentId) {
            this.service = service;
            this.environmentId = environmentId;
        }

        private String directoryId(String name) {
            if (name == null || name.isBlank()) {
                return null;
            }
            String key = name.trim();
            if (directoryCache.containsKey(key)) {
                return directoryCache.get(key);
            }
            ApiDirectory dir = directoryRepository.findByServiceIdAndName(service.getId(), key)
                    .orElseGet(() -> {
                        ApiDirectory created = directoryRepository.save(ApiDirectory.builder()
                                .id(UUID.randomUUID().toString())
                                .serviceId(service.getId())
                                .name(key)
                                .sort(directoryRepository.findByServiceIdOrderBySortAsc(service.getId()).size())
                                .build());
                        createdDirs.add(created.getId());
                        return created;
                    });
            directoryCache.put(key, dir.getId());
            return dir.getId();
        }

        private void save(String name, String method, String path, String directoryId,
                          Map<String, String> headers, String queryJson, String body, String script) {
            String normalizedPath = path == null || path.isBlank() ? "/" : path.trim();
            if (definitionRepository.existsByServiceIdAndMethodAndPath(service.getId(), method, normalizedPath)) {
                skipped++;
                return;
            }
            ApiDefinition d = ApiDefinition.builder()
                    .id(UUID.randomUUID().toString())
                    .name(name == null || name.isBlank() ? method + " " + normalizedPath : name)
                    .method(method)
                    .path(normalizedPath)
                    .serviceId(service.getId())
                    .directoryId(directoryId)
                    .headers(headers == null || headers.isEmpty() ? null : writeJson(headers))
                    .queryParams(queryJson)
                    .body(body)
                    .preRequestScript(script)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            definitionRepository.save(d);
            imported++;
        }

        private void applyBaseUrl(String baseUrl) {
            if (baseUrl == null || baseUrl.isBlank() || environmentId == null || environmentId.isBlank()) {
                return;
            }
            ApiServiceEnv se = serviceEnvRepository
                    .findByServiceIdAndEnvironmentId(service.getId(), environmentId)
                    .orElseGet(() -> ApiServiceEnv.builder()
                            .id(UUID.randomUUID().toString())
                            .serviceId(service.getId())
                            .environmentId(environmentId)
                            .build());
            se.setBaseUrl(baseUrl);
            se.setUpdatedAt(Instant.now());
            serviceEnvRepository.save(se);
        }
    }

    // ---------------------------------------------------------------- 内部

    /** 执行一次请求：前置脚本 -> 变量替换 -> 发送 -> 响应提取。 */
    private ApiCallResult execute(HttpClient client, String baseUrl, String envHeaders, ApiDefinition d,
                                  Map<String, String> vars, Map<String, String> envPersist) {
        String method = normalizeMethod(d.getMethod());
        try {
            runPreRequestScript(d.getPreRequestScript(), vars);
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return new ApiCallResult(d.getName(), method, d.getPath(), null, 0, false,
                    "前置脚本执行失败: " + msg, null, new LinkedHashMap<>(), new LinkedHashMap<>(vars), List.of());
        }
        long start = System.currentTimeMillis();
        try {
            String url = buildUrl(baseUrl, substitute(d.getPath(), vars), d.getQueryParams(), vars);
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(20));
            Map<String, String> headers = mergeHeaders(envHeaders, d.getHeaders());
            headers.replaceAll((k, v) -> substitute(v, vars));
            String body = substitute(d.getBody(), vars);
            boolean hasBody = body != null && !body.isBlank()
                    && !"GET".equals(method) && !"HEAD".equals(method);
            headers.forEach(builder::header);
            if (hasBody && headers.keySet().stream().noneMatch(k -> k.equalsIgnoreCase("Content-Type"))) {
                builder.header("Content-Type", "application/json");
            }
            HttpRequest.BodyPublisher publisher = hasBody
                    ? HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)
                    : HttpRequest.BodyPublishers.noBody();
            builder.method(method, publisher);
            HttpResponse<String> resp = client.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int duration = (int) (System.currentTimeMillis() - start);
            boolean ok = resp.statusCode() >= 200 && resp.statusCode() < 300;
            String snippet = resp.body() == null ? "" : resp.body();
            if (snippet.length() > 800) {
                snippet = snippet.substring(0, 800) + "...";
            }
            Map<String, String> extracted = new LinkedHashMap<>();
            List<String> warnings = new ArrayList<>();
            applyExtractors(d, resp, vars, extracted, envPersist, warnings);
            return new ApiCallResult(d.getName(), method, d.getPath(), resp.statusCode(), duration,
                    ok, ok ? null : ("HTTP " + resp.statusCode()), snippet, extracted,
                    new LinkedHashMap<>(vars), warnings);
        } catch (Exception e) {
            int duration = (int) (System.currentTimeMillis() - start);
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return new ApiCallResult(d.getName(), method, d.getPath(), null, duration, false,
                    "请求失败: " + msg, null, new LinkedHashMap<>(), new LinkedHashMap<>(vars), List.of());
        }
    }

    /** 按配置从响应中提取变量：JSON 路径 / 响应头 / 状态码 / 正则 / 整个响应体。 */
    private void applyExtractors(ApiDefinition d, HttpResponse<String> resp, Map<String, String> vars,
                                 Map<String, String> extracted, Map<String, String> envPersist,
                                 List<String> warnings) {
        if (d.getResponseExtractors() == null || d.getResponseExtractors().isBlank()) {
            return;
        }
        List<Map<String, Object>> configs;
        try {
            configs = objectMapper.readValue(d.getResponseExtractors(),
                    new TypeReference<List<Map<String, Object>>>() {
                    });
        } catch (Exception e) {
            warnings.add("响应提取配置不是合法 JSON");
            return;
        }
        String body = resp.body() == null ? "" : resp.body();
        for (Map<String, Object> cfg : configs) {
            String variable = str(cfg.get("variable"), null);
            if (variable == null || variable.isBlank()) {
                continue;
            }
            String source = str(cfg.get("source"), "JSON").toUpperCase();
            String expression = str(cfg.get("expression"), "");
            String value = extractValue(source, expression, body, resp);
            if (value == null) {
                value = str(cfg.get("defaultValue"), null);
            }
            if (value == null) {
                warnings.add("变量 " + variable + " 未提取到值");
                continue;
            }
            vars.put(variable, value);
            extracted.put(variable, value);
            if ("ENV".equalsIgnoreCase(str(cfg.get("scope"), "RUN"))) {
                envPersist.put(variable, value);
            }
        }
    }

    private String extractValue(String source, String expression, String body, HttpResponse<String> resp) {
        try {
            switch (source) {
                case "HEADER":
                    return resp.headers().firstValue(expression).orElse(null);
                case "STATUS":
                    return String.valueOf(resp.statusCode());
                case "REGEX": {
                    java.util.regex.Matcher m = Pattern.compile(expression).matcher(body);
                    if (!m.find()) {
                        return null;
                    }
                    return m.groupCount() > 0 ? m.group(1) : m.group();
                }
                case "BODY":
                    return body;
                case "JSON":
                default: {
                    if (body.isBlank()) {
                        return null;
                    }
                    com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(body);
                    com.fasterxml.jackson.databind.JsonNode node = jsonPath(root, expression);
                    if (node == null || node.isMissingNode() || node.isNull()) {
                        return null;
                    }
                    return node.isValueNode() ? node.asText() : node.toString();
                }
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** 轻量 JSON 路径：支持 data.token、items[0].id、$.data.token。 */
    private static com.fasterxml.jackson.databind.JsonNode jsonPath(
            com.fasterxml.jackson.databind.JsonNode root, String path) {
        if (path == null || path.isBlank()) {
            return root;
        }
        String p = path.trim();
        if (p.startsWith("$.")) {
            p = p.substring(2);
        } else if (p.startsWith("$")) {
            p = p.substring(1);
        }
        com.fasterxml.jackson.databind.JsonNode current = root;
        for (String raw : p.split("\\.")) {
            if (raw.isBlank()) {
                continue;
            }
            String name = raw.replaceAll("\\[\\d+]", "");
            if (!name.isBlank()) {
                if (current == null || !current.isObject()) {
                    return null;
                }
                current = current.get(name);
            }
            java.util.regex.Matcher idx = Pattern.compile("\\[(\\d+)]").matcher(raw);
            while (idx.find()) {
                if (current == null || !current.isArray()) {
                    return null;
                }
                int i = Integer.parseInt(idx.group(1));
                if (i < 0 || i >= current.size()) {
                    return null;
                }
                current = current.get(i);
            }
        }
        return current;
    }

    /** 执行前置脚本：安全沙箱（无 Java 访问）+ 3 秒超时。 */
    private void runPreRequestScript(String script, Map<String, String> vars) {
        if (script == null || script.isBlank()) {
            return;
        }
        SCRIPT_DEADLINE.set(System.currentTimeMillis() + SCRIPT_TIMEOUT_MS);
        Context cx = SCRIPT_FACTORY.enterContext();
        try {
            cx.setOptimizationLevel(-1);
            cx.setLanguageVersion(Context.VERSION_ES6);
            cx.setClassShutter(className -> false);
            Scriptable scope = cx.initSafeStandardObjects();
            // 用纯 JS 对象承载变量，避免暴露 Java Map（ClassShutter 会拦截）
            Scriptable varsObj = cx.newObject(scope);
            for (Map.Entry<String, String> e : vars.entrySet()) {
                ScriptableObject.putProperty(varsObj, e.getKey(), e.getValue());
            }
            scope.put("__vars", scope, varsObj);
            cx.evaluateString(scope, SCRIPT_PRELUDE, "pulse-prelude", 1, null);
            cx.evaluateString(scope, script, "pulse-pre-request", 1, null);
            for (Object id : varsObj.getIds()) {
                String key = String.valueOf(id);
                Object value = ScriptableObject.getProperty(varsObj, key);
                if (value != Scriptable.NOT_FOUND) {
                    vars.put(key, Context.toString(value));
                }
            }
        } catch (Error e) {
            throw new IllegalStateException(e.getMessage() == null ? "脚本执行失败" : e.getMessage());
        } finally {
            SCRIPT_DEADLINE.remove();
            Context.exit();
        }
    }

    /** 把 {{变量}} 替换为变量值；未定义的变量保持原样。 */
    private static String substitute(String text, Map<String, String> vars) {
        if (text == null || text.isEmpty() || vars.isEmpty()) {
            return text;
        }
        Matcher m = VAR_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String key = m.group(1);
            String val = vars.get(key);
            m.appendReplacement(sb, Matcher.quoteReplacement(val == null ? m.group(0) : val));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private String buildUrl(String baseUrl, String path, String queryJson, Map<String, String> vars) {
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
                String value = substitute(e.getValue(), vars);
                sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8))
                        .append('=')
                        .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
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

    /** 只把 ENV 作用域的变量写回环境，避免集合之间互相污染。 */
    private void persistEnvVars(Environment env, Map<String, String> updates) {
        if (env == null || updates.isEmpty()) {
            return;
        }
        Map<String, String> all = new LinkedHashMap<>(parseFlatJson(env.getVariables()));
        all.putAll(updates);
        String json = writeJson(all);
        if (!json.equals(env.getVariables())) {
            env.setVariables(json);
            environmentRepository.save(env);
        }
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
            // JSON 非法时忽略，按无参数处理
        }
        return map;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private static String normalizeMethod(String method) {
        return method == null || method.isBlank() ? "GET" : method.trim().toUpperCase();
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    /** 服务在某环境的 baseUrl 优先；未配置则回退环境全局 baseUrl。 */
    private String resolveBaseUrl(Environment env, ApiDefinition d, String fallback) {
        if (env == null || d.getServiceId() == null) {
            return fallback;
        }
        return serviceEnvRepository.findByServiceIdAndEnvironmentId(d.getServiceId(), env.getId())
                .map(ApiServiceEnv::getBaseUrl)
                .filter(url -> url != null && !url.isBlank())
                .orElse(fallback);
    }

    /** 请求头合并顺序：环境全局 < 服务环境公共头 < 接口自身头。 */
    private String resolveHeaders(Environment env, ApiDefinition d) {
        String headers = env == null ? null : env.getHeaders();
        if (env != null && d.getServiceId() != null) {
            String serviceHeaders = serviceEnvRepository
                    .findByServiceIdAndEnvironmentId(d.getServiceId(), env.getId())
                    .map(ApiServiceEnv::getHeaders).orElse(null);
            if (serviceHeaders != null && !serviceHeaders.isBlank()) {
                headers = mergeHeaderJson(headers, serviceHeaders);
            }
        }
        return headers;
    }

    private String mergeHeaderJson(String base, String override) {
        Map<String, String> merged = new LinkedHashMap<>(parseFlatJson(base));
        parseFlatJson(override).forEach((k, v) -> {
            merged.keySet().removeIf(existing -> existing.equalsIgnoreCase(k));
            merged.put(k, v);
        });
        return writeJson(merged);
    }

    /** 解析接口归属：服务为空则未分类；目录为空时按路径首段自动归类。 */
    private ServiceBinding resolveBinding(String serviceId, String directoryId, String path) {
        if (serviceId == null || serviceId.isBlank()) {
            return new ServiceBinding(null, null);
        }
        ApiService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> ApiException.badRequest("服务不存在: " + serviceId));
        if (directoryId != null && !directoryId.isBlank()) {
            ApiDirectory dir = directoryRepository.findById(directoryId)
                    .orElseThrow(() -> ApiException.badRequest("目录不存在: " + directoryId));
            if (!dir.getServiceId().equals(service.getId())) {
                throw ApiException.badRequest("目录不属于该服务");
            }
            return new ServiceBinding(service.getId(), dir.getId());
        }
        String segment = meaningfulSegment(path);
        if (segment == null) {
            return new ServiceBinding(service.getId(), null);
        }
        ApiDirectory dir = directoryRepository.findByServiceIdAndName(service.getId(), segment)
                .orElseGet(() -> directoryRepository.save(ApiDirectory.builder()
                        .id(UUID.randomUUID().toString())
                        .serviceId(service.getId())
                        .name(segment)
                        .sort(directoryRepository.findByServiceIdOrderBySortAsc(service.getId()).size())
                        .build()));
        return new ServiceBinding(service.getId(), dir.getId());
    }

    /** 取路径中第一个有业务含义的段；全是通用段时返回 null。 */
    private static String meaningfulSegment(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        String p = path.trim();
        int q = p.indexOf('?');
        if (q >= 0) {
            p = p.substring(0, q);
        }
        if (p.startsWith("http://") || p.startsWith("https://")) {
            try {
                p = URI.create(p).getPath();
            } catch (Exception ignored) {
                // 保持原样
            }
        }
        for (String seg : p.split("/")) {
            String s = seg.trim();
            if (s.isEmpty() || s.startsWith("{") || s.startsWith(":")) {
                continue;
            }
            if (GENERIC_SEGMENTS.contains(s.toLowerCase())) {
                continue;
            }
            return s;
        }
        return null;
    }

    private record ServiceBinding(String serviceId, String directoryId) {
    }

    private String serviceName(String serviceId) {
        if (serviceId == null || serviceId.isBlank()) {
            return null;
        }
        return serviceRepository.findById(serviceId).map(ApiService::getName).orElse(null);
    }

    private String directoryName(String directoryId) {
        if (directoryId == null || directoryId.isBlank()) {
            return null;
        }
        return directoryRepository.findById(directoryId).map(ApiDirectory::getName).orElse(null);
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
                d.getServiceId(), serviceName(d.getServiceId()),
                d.getDirectoryId(), directoryName(d.getDirectoryId()),
                d.getDescription(), d.getHeaders(), d.getQueryParams(), d.getBody(),
                d.getPreRequestScript(), d.getResponseExtractors(), d.getCreatedAt(), d.getUpdatedAt());
    }

    private CollectionResponse toCollection(ApiCollection c, int itemCount) {
        return new CollectionResponse(c.getId(), c.getName(), c.getDescription(), itemCount,
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
