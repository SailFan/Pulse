package com.pulse.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.ApiCollection;
import com.pulse.domain.ApiDefinition;
import com.pulse.domain.ApiDirectory;
import com.pulse.domain.ApiService;
import com.pulse.dto.ApiTestingDtos.AddItemsRequest;
import com.pulse.dto.ApiTestingDtos.ApiDefinitionRequest;
import com.pulse.dto.ApiTestingDtos.CollectionRequest;
import com.pulse.repository.ApiCollectionRepository;
import com.pulse.repository.ApiDefinitionRepository;
import com.pulse.repository.ApiDirectoryRepository;
import com.pulse.repository.ApiServiceRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 大模型可调用的平台工具：服务/接口查询、接口新增与编辑、用例集合查询与创建。
 * 只提供查询与新增/修改，不提供删除，避免模型误删数据。
 */
@Service
@RequiredArgsConstructor
public class AiToolService {

    private final ApiTestingService apiTestingService;
    private final ApiDefinitionRepository definitionRepository;
    private final ApiServiceRepository serviceRepository;
    private final ApiDirectoryRepository directoryRepository;
    private final ApiCollectionRepository collectionRepository;
    private final ObjectMapper objectMapper;

    public String execute(String name, String argsJson) {
        try {
            Map<String, Object> args = parseArgs(argsJson);
            Object data = switch (name) {
                case "list_api_services" -> listServices();
                case "list_apis" -> listApis(args);
                case "get_api" -> getApi(args);
                case "create_api" -> createApi(args);
                case "update_api" -> updateApi(args);
                case "list_collections" -> listCollections();
                case "get_collection" -> getCollection(args);
                case "create_collection" -> createCollection(args);
                case "add_apis_to_collection" -> addApisToCollection(args);
                default -> throw ApiException.badRequest("未知工具: " + name);
            };
            return objectMapper.writeValueAsString(Map.of("success", true, "data", data));
        } catch (Exception e) {
            try {
                return objectMapper.writeValueAsString(Map.of("success", false,
                        "error", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            } catch (Exception ignored) {
                return "{\"success\":false,\"error\":\"工具执行失败\"}";
            }
        }
    }

    // ---------------------------------------------------------------- 查询

    private Object listServices() {
        List<ApiService> services = serviceRepository.findAllByOrderByCreatedAtAsc();
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApiService s : services) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", s.getId());
            item.put("name", s.getName());
            item.put("code", s.getCode());
            item.put("owner", s.getOwner());
            item.put("apiCount", definitionRepository.countByServiceId(s.getId()));
            item.put("directories", directoryRepository.findByServiceIdOrderBySortAsc(s.getId()).stream()
                    .map(ApiDirectory::getName).toList());
            result.add(item);
        }
        return result;
    }

    private Object listApis(Map<String, Object> args) {
        String serviceName = str(args, "serviceName");
        String keyword = str(args, "keyword");
        String method = str(args, "method");
        String serviceId = null;
        if (serviceName != null && !serviceName.isBlank()) {
            serviceId = findServiceByName(serviceName).getId();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApiDefinition d : definitionRepository.findAllByOrderByCreatedAtDesc()) {
            if (serviceId != null && !serviceId.equals(d.getServiceId())) {
                continue;
            }
            if (method != null && !method.isBlank() && !method.equalsIgnoreCase(d.getMethod())) {
                continue;
            }
            if (keyword != null && !keyword.isBlank()) {
                String k = keyword.toLowerCase();
                boolean hit = (d.getName() != null && d.getName().toLowerCase().contains(k))
                        || (d.getPath() != null && d.getPath().toLowerCase().contains(k));
                if (!hit) {
                    continue;
                }
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", d.getId());
            item.put("name", d.getName());
            item.put("method", d.getMethod());
            item.put("path", d.getPath());
            item.put("serviceName", serviceName(d.getServiceId()));
            item.put("directoryName", directoryName(d.getDirectoryId()));
            result.add(item);
            if (result.size() >= 50) {
                break;
            }
        }
        return result;
    }

    private Object getApi(Map<String, Object> args) {
        ApiDefinition d = findApi(str(args, "apiId"), str(args, "name"));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", d.getId());
        item.put("name", d.getName());
        item.put("method", d.getMethod());
        item.put("path", d.getPath());
        item.put("serviceName", serviceName(d.getServiceId()));
        item.put("directoryName", directoryName(d.getDirectoryId()));
        item.put("description", d.getDescription());
        item.put("headers", d.getHeaders());
        item.put("queryParams", d.getQueryParams());
        item.put("body", d.getBody());
        item.put("preRequestScript", d.getPreRequestScript());
        return item;
    }

    private Object listCollections() {
        return apiTestingService.listCollections();
    }

    private Object getCollection(Map<String, Object> args) {
        ApiCollection c = findCollection(str(args, "collectionId"), str(args, "name"));
        return apiTestingService.getCollection(c.getId());
    }

    // ---------------------------------------------------------------- 新增 / 编辑

    private Object createApi(Map<String, Object> args) {
        String serviceName = str(args, "serviceName");
        String directoryName = str(args, "directoryName");
        String serviceId = null;
        String directoryId = null;
        if (serviceName != null && !serviceName.isBlank()) {
            ApiService service = findServiceByName(serviceName);
            serviceId = service.getId();
            if (directoryName != null && !directoryName.isBlank()) {
                directoryId = findOrCreateDirectory(serviceId, directoryName);
            }
        }
        ApiDefinitionRequest req = new ApiDefinitionRequest(
                required(args, "name"),
                str(args, "method") == null ? "GET" : str(args, "method"),
                required(args, "path"),
                serviceId,
                directoryId,
                str(args, "description"),
                str(args, "headers"),
                str(args, "queryParams"),
                str(args, "body"),
                str(args, "preRequestScript"),
                str(args, "responseExtractors"));
        return apiTestingService.createDefinition(req);
    }

    private Object updateApi(Map<String, Object> args) {
        ApiDefinition current = findApi(str(args, "apiId"), str(args, "name"));
        String serviceId = current.getServiceId();
        String directoryId = current.getDirectoryId();
        String serviceName = str(args, "serviceName");
        if (serviceName != null && !serviceName.isBlank()) {
            serviceId = findServiceByName(serviceName).getId();
            String directoryName = str(args, "directoryName");
            if (directoryName != null && !directoryName.isBlank()) {
                directoryId = findOrCreateDirectory(serviceId, directoryName);
            }
        }
        ApiDefinitionRequest req = new ApiDefinitionRequest(
                args.containsKey("newName") && str(args, "newName") != null ? str(args, "newName")
                        : (args.containsKey("name") && str(args, "name") != null ? str(args, "name") : current.getName()),
                args.containsKey("method") && str(args, "method") != null ? str(args, "method") : current.getMethod(),
                args.containsKey("path") && str(args, "path") != null ? str(args, "path") : current.getPath(),
                serviceId,
                directoryId,
                args.containsKey("description") ? str(args, "description") : current.getDescription(),
                args.containsKey("headers") ? str(args, "headers") : current.getHeaders(),
                args.containsKey("queryParams") ? str(args, "queryParams") : current.getQueryParams(),
                args.containsKey("body") ? str(args, "body") : current.getBody(),
                args.containsKey("preRequestScript") ? str(args, "preRequestScript") : current.getPreRequestScript(),
                args.containsKey("responseExtractors") ? str(args, "responseExtractors") : current.getResponseExtractors());
        return apiTestingService.updateDefinition(current.getId(), req);
    }

    private Object createCollection(Map<String, Object> args) {
        ApiCollection created = collectionRepository.save(ApiCollection.builder()
                .id(UUID.randomUUID().toString())
                .name(required(args, "name"))
                .description(str(args, "description"))
                .createdAt(java.time.Instant.now())
                .updatedAt(java.time.Instant.now())
                .build());
        List<String> apiIds = stringList(args.get("apiIds"));
        if (!apiIds.isEmpty()) {
            apiTestingService.addItems(created.getId(), new AddItemsRequest(apiIds));
        }
        return Map.of("id", created.getId(), "name", created.getName(),
                "addedApis", apiIds.size());
    }

    private Object addApisToCollection(Map<String, Object> args) {
        ApiCollection collection = findCollection(str(args, "collectionId"), str(args, "collectionName"));
        List<String> apiIds = stringList(args.get("apiIds"));
        for (String name : stringList(args.get("apiNames"))) {
            apiIds.add(findApi(null, name).getId());
        }
        if (apiIds.isEmpty()) {
            throw ApiException.badRequest("需要提供 apiIds 或 apiNames");
        }
        apiTestingService.addItems(collection.getId(), new AddItemsRequest(apiIds));
        return Map.of("collectionId", collection.getId(), "collectionName", collection.getName(),
                "added", apiIds.size());
    }

    // ---------------------------------------------------------------- 内部

    private Map<String, Object> parseArgs(String argsJson) {
        if (argsJson == null || argsJson.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(argsJson, new TypeReference<Map<String, Object>>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (Exception e) {
            throw ApiException.badRequest("工具参数不是合法 JSON: " + argsJson);
        }
    }

    private ApiService findServiceByName(String name) {
        if (name == null || name.isBlank()) {
            throw ApiException.badRequest("缺少服务名");
        }
        return serviceRepository.findAllByOrderByCreatedAtAsc().stream()
                .filter(s -> s.getName() != null && s.getName().equalsIgnoreCase(name.trim()))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("服务不存在: " + name
                        + "；可用服务: " + serviceRepository.findAllByOrderByCreatedAtAsc().stream()
                        .map(ApiService::getName).toList()));
    }

    private ApiDefinition findApi(String apiId, String name) {
        if (apiId != null && !apiId.isBlank()) {
            return definitionRepository.findById(apiId)
                    .orElseThrow(() -> ApiException.badRequest("接口不存在: " + apiId));
        }
        if (name == null || name.isBlank()) {
            throw ApiException.badRequest("需要提供 apiId 或 name");
        }
        List<ApiDefinition> all = definitionRepository.findAllByOrderByCreatedAtDesc();
        for (ApiDefinition d : all) {
            if (d.getName() != null && d.getName().equalsIgnoreCase(name.trim())) {
                return d;
            }
        }
        List<ApiDefinition> fuzzy = all.stream()
                .filter(d -> d.getName() != null && d.getName().contains(name.trim()))
                .limit(5).toList();
        if (fuzzy.size() == 1) {
            return fuzzy.get(0);
        }
        if (fuzzy.size() > 1) {
            throw ApiException.badRequest("接口名不唯一，请提供 apiId: "
                    + fuzzy.stream().map(d -> d.getName() + "(" + d.getId() + ")").toList());
        }
        throw ApiException.badRequest("接口不存在: " + name);
    }

    private ApiCollection findCollection(String collectionId, String name) {
        if (collectionId != null && !collectionId.isBlank()) {
            return collectionRepository.findById(collectionId)
                    .orElseThrow(() -> ApiException.badRequest("用例集合不存在: " + collectionId));
        }
        if (name == null || name.isBlank()) {
            throw ApiException.badRequest("需要提供 collectionId 或 name");
        }
        return collectionRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(name.trim()))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("用例集合不存在: " + name));
    }

    private String findOrCreateDirectory(String serviceId, String name) {
        return directoryRepository.findByServiceIdAndName(serviceId, name)
                .map(ApiDirectory::getId)
                .orElseGet(() -> directoryRepository.save(ApiDirectory.builder()
                        .id(UUID.randomUUID().toString())
                        .serviceId(serviceId)
                        .name(name)
                        .sort(directoryRepository.findByServiceIdOrderBySortAsc(serviceId).size())
                        .build()).getId());
    }

    private String serviceName(String serviceId) {
        if (serviceId == null) {
            return null;
        }
        return serviceRepository.findById(serviceId).map(ApiService::getName).orElse(null);
    }

    private String directoryName(String directoryId) {
        if (directoryId == null) {
            return null;
        }
        return directoryRepository.findById(directoryId).map(ApiDirectory::getName).orElse(null);
    }

    private static String str(Map<String, Object> args, String key) {
        Object v = args.get(key);
        return v == null ? null : String.valueOf(v);
    }

    private static String required(Map<String, Object> args, String key) {
        String v = str(args, key);
        if (v == null || v.isBlank()) {
            throw ApiException.badRequest("缺少参数: " + key);
        }
        return v;
    }

    @SuppressWarnings("unchecked")
    private static List<String> stringList(Object value) {
        List<String> list = new ArrayList<>();
        if (value instanceof List<?> items) {
            for (Object item : items) {
                if (item != null) {
                    list.add(String.valueOf(item));
                }
            }
        }
        return list;
    }
}
