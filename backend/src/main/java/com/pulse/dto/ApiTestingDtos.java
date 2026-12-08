package com.pulse.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;

public final class ApiTestingDtos {

    private ApiTestingDtos() {
    }

    public record ApiDefinitionRequest(
            @NotBlank(message = "接口名不能为空") String name,
            @NotBlank(message = "请求方法不能为空") String method,
            @NotBlank(message = "路径不能为空") String path,
            String description,
            String headers,
            String queryParams,
            String body) {
    }

    public record ApiDefinitionResponse(
            String id,
            String name,
            String method,
            String path,
            String description,
            String headers,
            String queryParams,
            String body,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record CollectionRequest(
            @NotBlank(message = "集合名不能为空") String name,
            String description) {
    }

    public record CollectionResponse(
            String id,
            String name,
            String description,
            int itemCount,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record CollectionItemResponse(
            String id,
            String apiId,
            String name,
            String method,
            String path,
            int seq) {
    }

    public record CollectionDetail(
            String id,
            String name,
            String description,
            List<CollectionItemResponse> items,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record AddItemsRequest(List<String> apiIds) {
    }

    public record RunCollectionRequest(String environmentId) {
    }

    /** 单个接口的执行结果。 */
    public record ApiCallResult(
            String name,
            String method,
            String path,
            Integer status,
            int durationMs,
            boolean passed,
            String error,
            String responseSnippet) {
    }

    public record ApiRunResponse(
            String id,
            String collectionId,
            String collectionName,
            String environmentId,
            String status,
            int total,
            int passed,
            int failed,
            long durationMs,
            List<ApiCallResult> results,
            Instant createdAt) {
    }

    public record ApiRunSummary(
            String id,
            String collectionId,
            String collectionName,
            String environmentId,
            String status,
            int total,
            int passed,
            int failed,
            long durationMs,
            Instant createdAt) {
    }
}
