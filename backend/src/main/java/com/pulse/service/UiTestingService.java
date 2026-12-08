package com.pulse.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.Environment;
import com.pulse.domain.UiCase;
import com.pulse.domain.UiRun;
import com.pulse.dto.UiTestingDtos.CiPayload;
import com.pulse.dto.UiTestingDtos.UiCaseRequest;
import com.pulse.dto.UiTestingDtos.UiCaseResponse;
import com.pulse.dto.UiTestingDtos.UiRunCallbackRequest;
import com.pulse.dto.UiTestingDtos.UiRunResponse;
import com.pulse.repository.EnvironmentRepository;
import com.pulse.repository.UiCaseRepository;
import com.pulse.repository.UiRunRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UI 测试：用例编排 + CI 触发 + 回调。
 * 平台不内置浏览器，执行交给 CI（Playwright/Selenium），这样天然适配持续集成。
 */
@Service
@RequiredArgsConstructor
public class UiTestingService {

    private static final Set<String> RUN_STATUS = Set.of("PENDING", "TRIGGERED", "SUCCESS", "FAILED");

    private final UiCaseRepository caseRepository;
    private final UiRunRepository runRepository;
    private final EnvironmentRepository environmentRepository;
    private final ObjectMapper objectMapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public List<UiCaseResponse> list() {
        return caseRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public UiCaseResponse get(String id) {
        return toResponse(findCase(id));
    }

    @Transactional
    public UiCaseResponse create(UiCaseRequest req) {
        Instant now = Instant.now();
        UiCase c = UiCase.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .browser(normalizeBrowser(req.browser()))
                .steps(req.steps())
                .ciWebhook(req.ciWebhook())
                .ciToken(req.ciToken())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toResponse(caseRepository.save(c));
    }

    @Transactional
    public UiCaseResponse update(String id, UiCaseRequest req) {
        UiCase c = findCase(id);
        c.setName(req.name());
        c.setDescription(req.description());
        c.setBrowser(normalizeBrowser(req.browser()));
        c.setSteps(req.steps());
        c.setCiWebhook(req.ciWebhook());
        if (req.ciToken() != null) {
            // 允许显式传空串清空 token；不传则保留原 token
            c.setCiToken(req.ciToken().isBlank() ? null : req.ciToken());
        }
        c.setUpdatedAt(Instant.now());
        return toResponse(caseRepository.save(c));
    }

    @Transactional
    public void delete(String id) {
        findCase(id);
        caseRepository.deleteById(id);
    }

    /** 触发一次执行：有 Webhook 就调用 CI，否则置为 PENDING 等 CI 回调。 */
    @Transactional
    public UiRunResponse trigger(String caseId, String triggerType, String environmentId) {
        UiCase c = findCase(caseId);
        String baseUrl = null;
        if (environmentId != null && !environmentId.isBlank()) {
            Environment env = environmentRepository.findById(environmentId).orElse(null);
            baseUrl = env == null ? null : env.getBaseUrl();
        }
        Instant now = Instant.now();
        UiRun run = UiRun.builder()
                .id(UUID.randomUUID().toString())
                .caseId(c.getId())
                .caseName(c.getName())
                .status("PENDING")
                .triggerType(triggerType == null || triggerType.isBlank() ? "MANUAL" : triggerType)
                .createdAt(now)
                .updatedAt(now)
                .build();
        run = runRepository.save(run);
        if (c.getCiWebhook() == null || c.getCiWebhook().isBlank()) {
            run.setMessage("未配置 CI Webhook：请在 CI 中执行该用例，并回调 /api/ui-runs/" + run.getId() + "/callback");
            return toRun(runRepository.save(run));
        }
        try {
            CiPayload payload = new CiPayload(run.getId(), c.getId(), c.getName(), c.getBrowser(),
                    c.getSteps(), baseUrl, List.of("pulse-ui"));
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(c.getCiWebhook()))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8));
            if (c.getCiToken() != null && !c.getCiToken().isBlank()) {
                b.header("Authorization", "Bearer " + c.getCiToken().trim());
            }
            HttpResponse<String> resp = http.send(b.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            boolean ok = resp.statusCode() >= 200 && resp.statusCode() < 300;
            run.setStatus(ok ? "TRIGGERED" : "FAILED");
            run.setMessage(ok
                    ? "已触发 CI（HTTP " + resp.statusCode() + "），等待回调"
                    : "CI 触发失败：HTTP " + resp.statusCode());
        } catch (Exception e) {
            run.setStatus("FAILED");
            run.setMessage("CI 触发失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        run.setUpdatedAt(Instant.now());
        return toRun(runRepository.save(run));
    }

    /** CI 回调：上报最终结果。 */
    @Transactional
    public UiRunResponse callback(String runId, UiRunCallbackRequest req) {
        UiRun run = runRepository.findById(runId)
                .orElseThrow(() -> ApiException.notFound("UI 运行记录不存在: " + runId));
        String status = req.status() == null ? "" : req.status().trim().toUpperCase();
        if (!RUN_STATUS.contains(status) || "PENDING".equals(status) || "TRIGGERED".equals(status)) {
            throw ApiException.badRequest("回调状态只能是 SUCCESS 或 FAILED");
        }
        run.setStatus(status);
        run.setMessage(req.message());
        run.setUpdatedAt(Instant.now());
        return toRun(runRepository.save(run));
    }

    public List<UiRunResponse> listRuns(String caseId) {
        List<UiRun> runs = (caseId == null || caseId.isBlank())
                ? runRepository.findTop50ByOrderByCreatedAtDesc()
                : runRepository.findTop50ByCaseIdOrderByCreatedAtDesc(caseId);
        return runs.stream().map(this::toRun).toList();
    }

    private UiCase findCase(String id) {
        return caseRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("UI 用例不存在: " + id));
    }

    private static String normalizeBrowser(String browser) {
        return browser == null || browser.isBlank() ? "chrome" : browser.trim().toLowerCase();
    }

    private UiCaseResponse toResponse(UiCase c) {
        return new UiCaseResponse(c.getId(), c.getName(), c.getDescription(), c.getBrowser(),
                c.getSteps(), stepCount(c.getSteps()), c.getCiWebhook(),
                c.getCiWebhook() != null && !c.getCiWebhook().isBlank(),
                c.getCreatedAt(), c.getUpdatedAt());
    }

    private int stepCount(String steps) {
        if (steps == null || steps.isBlank()) {
            return 0;
        }
        try {
            var node = objectMapper.readTree(steps);
            return node.isArray() ? node.size() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private UiRunResponse toRun(UiRun r) {
        return new UiRunResponse(r.getId(), r.getCaseId(), r.getCaseName(), r.getStatus(),
                r.getTriggerType(), r.getMessage(), r.getCreatedAt(), r.getUpdatedAt());
    }
}
