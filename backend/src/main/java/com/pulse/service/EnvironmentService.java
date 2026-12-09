package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Environment;
import com.pulse.dto.EnvironmentDtos.CreateEnvironmentRequest;
import com.pulse.dto.EnvironmentDtos.EnvironmentResponse;
import com.pulse.repository.EnvironmentRepository;
import com.pulse.repository.PlanRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EnvironmentService {

    private final EnvironmentRepository environmentRepository;
    private final PlanRepository planRepository;

    public List<EnvironmentResponse> list() {
        return environmentRepository.findAll().stream().map(this::toResponse).toList();
    }

    public EnvironmentResponse create(CreateEnvironmentRequest req) {
        Environment env = Environment.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .type(parseType(req.type()))
                .baseUrl(req.baseUrl())
                .description(req.description())
                .headers(req.headers())
                .variables(req.variables())
                .connectTimeoutMs(req.connectTimeoutMs())
                .readTimeoutMs(req.readTimeoutMs())
                .credentialId(req.credentialId())
                .createdAt(Instant.now())
                .build();
        return toResponse(environmentRepository.save(env));
    }

    public EnvironmentResponse update(String id, CreateEnvironmentRequest req) {
        Environment env = environmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("环境不存在: " + id));
        env.setName(req.name());
        env.setType(parseType(req.type()));
        env.setBaseUrl(req.baseUrl());
        env.setDescription(req.description());
        env.setHeaders(req.headers());
        env.setVariables(req.variables());
        env.setConnectTimeoutMs(req.connectTimeoutMs());
        env.setReadTimeoutMs(req.readTimeoutMs());
        env.setCredentialId(req.credentialId());
        return toResponse(environmentRepository.save(env));
    }

    public void delete(String id) {
        Environment env = environmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("环境不存在: " + id));
        if (planRepository.countByEnvironmentId(id) > 0) {
            throw ApiException.badRequest("该环境被测试计划引用，无法删除");
        }
        environmentRepository.delete(env);
    }

    private static String parseType(String type) {
        try {
            return Environment.Type.valueOf(type.trim().toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("不支持的环境类型: " + type + "（可选 TEST/STAGING/PERF/PROD）");
        }
    }

    private EnvironmentResponse toResponse(Environment e) {
        return new EnvironmentResponse(e.getId(), e.getName(), e.getType(), e.getBaseUrl(), e.getDescription(),
                e.getHeaders(), e.getVariables(), e.getConnectTimeoutMs(), e.getReadTimeoutMs(), e.getCredentialId());
    }
}
