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
            String serviceId,
            String directoryId,
            String description,
            String headers,
            String queryParams,
            String body,
            String preRequestScript,
            String responseExtractors) {
    }

    public record ApiDefinitionResponse(
            String id,
            String name,
            String method,
            String path,
            String serviceId,
            String serviceName,
            String directoryId,
            String directoryName,
            String description,
            String headers,
            String queryParams,
            String body,
            String preRequestScript,
            String responseExtractors,
            Instant createdAt,
            Instant updatedAt) {
    }

    // ---------------------------------------------------------------- 服务 / 目录

    public record ServiceRequest(
            @NotBlank(message = "服务名不能为空") String name,
            String code,
            String description,
            String owner) {
    }

    public record ServiceResponse(
            String id,
            String name,
            String code,
            String description,
            String owner,
            int apiCount,
            int directoryCount,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record DirectoryRequest(
            @NotBlank(message = "目录名不能为空") String name) {
    }

    public record DirectoryResponse(
            String id,
            String serviceId,
            String name,
            int apiCount) {
    }

    /** 服务在某环境下的公共配置。 */
    public record ServiceEnvRequest(
            @NotBlank(message = "环境不能为空") String environmentId,
            String baseUrl,
            String headers) {
    }

    public record ServiceEnvResponse(
            String id,
            String serviceId,
            String environmentId,
            String environmentName,
            String baseUrl,
            String headers,
            Instant updatedAt) {
    }

    // ---------------------------------------------------------------- 导入

    /** 导入请求：content 为文件原文（JSON 或 YAML），serviceId 为空时按文件信息自动建服务。 */
    public record ImportRequest(
            String fileName,
            String content,
            String serviceId,
            String environmentId) {
    }

    public record ImportResult(
            String format,
            String serviceId,
            String serviceName,
            int total,
            int imported,
            int skipped,
            int directories,
            java.util.List<String> errors) {
    }

    // ---------------------------------------------------------------- 由接口生成性能场景

    public record PerfGenerateRequest(
            String name,
            String environmentId,
            Double targetP95,
            Double targetErrorRate,
            String testDataId) {
    }

    public record PerfGenerateResponse(
            String scriptId,
            String planId,
            String className,
            String script,
            java.util.List<String> warnings) {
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
            java.util.Map<String, String> variables,
            Instant lastRunAt,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record AddItemsRequest(List<String> apiIds) {
    }

    public record RunCollectionRequest(String environmentId) {
    }

    /** 每个接口的执行结果。 */
    public record ApiCallResult(
            String name,
            String method,
            String path,
            Integer status,
            int durationMs,
            boolean passed,
            String error,
            String responseSnippet,
            java.util.Map<String, String> extracted,
            java.util.Map<String, String> variables,
            java.util.List<String> warnings) {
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
            java.util.Map<String, String> variables,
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
