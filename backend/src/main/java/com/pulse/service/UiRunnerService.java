package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.UiRunner;
import com.pulse.dto.UiRunnerDtos.CreateUiRunnerRequest;
import com.pulse.dto.UiRunnerDtos.UiRunnerResponse;
import com.pulse.repository.UiRunnerRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** UI Runner 管理：注册、心跳、在线状态与资源信息（与 Injector 同一模式）。 */
@Service
@RequiredArgsConstructor
public class UiRunnerService {

    private final UiRunnerRepository runnerRepository;
    private final ObjectMapper objectMapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public List<UiRunnerResponse> list() {
        return runnerRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public UiRunnerResponse create(CreateUiRunnerRequest req) {
        UiRunner runner = UiRunner.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .baseUrl(normalizeUrl(req.baseUrl()))
                .status("OFFLINE")
                .createdAt(Instant.now())
                .build();
        runner = runnerRepository.save(runner);
        heartbeat(runner);
        return toResponse(runnerRepository.save(runner));
    }

    public UiRunnerResponse update(String id, CreateUiRunnerRequest req) {
        UiRunner runner = findById(id);
        runner.setName(req.name());
        runner.setBaseUrl(normalizeUrl(req.baseUrl()));
        return toResponse(runnerRepository.save(runner));
    }

    public void delete(String id) {
        runnerRepository.delete(findById(id));
    }

    /** 执行时选择：指定 runner 优先；否则第一个在线 runner。 */
    public UiRunner resolve(String runnerId, String fallbackUrl) {        if (runnerId != null && !runnerId.isBlank()) {
            UiRunner runner = runnerRepository.findById(runnerId)
                    .orElseThrow(() -> ApiException.badRequest("UI Runner 不存在: " + runnerId));
            if (!"ONLINE".equals(runner.getStatus())) {
                throw ApiException.badRequest("UI Runner 离线: " + runner.getName());
            }
            return runner;
        }
        return runnerRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(r -> "ONLINE".equals(r.getStatus()))
                .findFirst()
                .orElse(null);
    }

    /** 轮询用：按 id 取 baseUrl。 */
    public String baseUrlOf(String runnerId) {
        if (runnerId == null || runnerId.isBlank()) {
            return null;
        }
        return runnerRepository.findById(runnerId).map(UiRunner::getBaseUrl).orElse(null);
    }

    /** 每 10 秒拉取 runner 的 /api/info，更新在线状态和资源。 */
    @Scheduled(fixedRate = 10_000, initialDelay = 5_000)
    public void heartbeatAll() {
        for (UiRunner runner : runnerRepository.findAll()) {
            heartbeat(runner);
            runnerRepository.save(runner);
        }
    }

    @SuppressWarnings("unchecked")
    private void heartbeat(UiRunner runner) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(runner.getBaseUrl() + "/api/info"))
                    .timeout(Duration.ofSeconds(3)).GET().build();
            HttpResponse<String> resp = http.send(request,
                    HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                Map<String, Object> info = objectMapper.readValue(resp.body(), Map.class);
                runner.setStatus("ONLINE");
                runner.setLastHeartbeat(Instant.now());
                runner.setBrowser(str(info.get("browser")));
                runner.setVersion(str(info.get("version")));
                runner.setSystemCpu(num(info.get("systemCpu")));
                runner.setMemUsedBytes(lng(info.get("memUsedBytes")));
                runner.setMemTotalBytes(lng(info.get("memTotalBytes")));
                return;
            }
        } catch (Exception ignored) {
            // 不可达 -> 离线
        }
        runner.setStatus("OFFLINE");
    }

    private UiRunner findById(String id) {
        return runnerRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("UI Runner 不存在: " + id));
    }

    private static String normalizeUrl(String url) {
        String u = url.trim();
        return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Double num(Object value) {
        return value instanceof Number n ? n.doubleValue() : null;
    }

    private static Long lng(Object value) {
        return value instanceof Number n ? n.longValue() : null;
    }

    private UiRunnerResponse toResponse(UiRunner r) {
        return new UiRunnerResponse(r.getId(), r.getName(), r.getBaseUrl(), r.getStatus(),
                r.getLastHeartbeat(), r.getBrowser(), r.getVersion(),
                r.getSystemCpu(), r.getMemUsedBytes(), r.getMemTotalBytes(), r.getCreatedAt());
    }
}
