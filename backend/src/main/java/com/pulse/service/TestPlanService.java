package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.common.CronSupport;
import com.pulse.domain.Credential;
import com.pulse.domain.Plan;
import com.pulse.domain.Report;
import com.pulse.domain.Task;
import com.pulse.domain.TestPlan;
import com.pulse.domain.TestPlanItem;
import com.pulse.dto.ApiTestingDtos.RunCollectionRequest;
import com.pulse.dto.PlanDtos.CreateRunRequest;
import com.pulse.dto.TaskDtos.TaskResponse;
import com.pulse.dto.ReportDtos.ErrorDetail;
import com.pulse.dto.TestPlanDtos.CreateTestPlanRequest;
import com.pulse.dto.TestPlanDtos.ErrorCategoryStat;
import com.pulse.dto.TestPlanDtos.PlanItemInput;
import com.pulse.dto.TestPlanDtos.RunTestPlanRequest;
import com.pulse.dto.TestPlanDtos.ScheduleRequest;
import com.pulse.dto.TestPlanDtos.TestPlanDetail;
import com.pulse.dto.TestPlanDtos.TestPlanItemResponse;
import com.pulse.dto.TestPlanDtos.TestPlanResponse;
import com.pulse.dto.TestPlanDtos.TestPlanResult;
import com.pulse.repository.ApiCollectionRepository;
import com.pulse.repository.CredentialRepository;
import com.pulse.repository.PlanRepository;
import com.pulse.repository.ReportRepository;
import com.pulse.repository.TaskRepository;
import com.pulse.repository.TestPlanItemRepository;
import com.pulse.repository.TestPlanRepository;
import com.pulse.repository.UiCaseRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TestPlanService {

    private final TestPlanRepository testPlanRepository;
    private final TestPlanItemRepository testPlanItemRepository;
    private final PlanRepository planRepository;
    private final TaskRepository taskRepository;
    private final ReportRepository reportRepository;
    private final ReportService reportService;
    private final PlanService planService;
    private final TaskService taskService;
    private final CredentialRepository credentialRepository;
    private final AiService aiService;
    private final ApiCollectionRepository apiCollectionRepository;
    private final UiCaseRepository uiCaseRepository;
    private final ApiTestingService apiTestingService;
    private final UiTestingService uiTestingService;

    public List<TestPlanResponse> list() {
        return testPlanRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public TestPlanDetail get(String id) {
        TestPlan tp = findById(id);
        List<TestPlanItem> rawItems = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(id);
        List<TestPlanItemResponse> items = rawItems.stream()
                .map(this::toItemResponse).toList();
        List<TestPlanResult> taskResults = taskRepository.findByTestPlanIdOrderByCreatedAtDesc(id).stream()
                .map(this::toResult).toList();
        return new TestPlanDetail(tp.getId(), tp.getName(), tp.getDescription(),
                planType(rawItems), tp.getEnvironmentId(),
                Boolean.TRUE.equals(tp.getScheduleEnabled()), tp.getScheduleCron(), tp.getLastTriggeredAt(),
                tp.getCreatedAt(), tp.getUpdatedAt(), items, taskResults);
    }

    @Transactional
    public TestPlanResponse create(CreateTestPlanRequest req) {
        Instant now = Instant.now();
        TestPlan tp = testPlanRepository.save(TestPlan.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .environmentId(req.environmentId())
                .scheduleEnabled(false)
                .createdAt(now)
                .updatedAt(now)
                .build());
        int seq = 0;
        List<PlanItemInput> inputs = new ArrayList<>();
        if (req.items() != null) {
            inputs.addAll(req.items());
        } else if (req.scenarioIds() != null) {
            req.scenarioIds().forEach(sid -> inputs.add(new PlanItemInput("PERF", sid)));
        }
        for (PlanItemInput input : inputs) {
            String type = input.itemType() == null ? "PERF" : input.itemType().trim().toUpperCase();
            String refId = input.refId();
            if (refId == null || refId.isBlank()) {
                continue;
            }
            switch (type) {
                case "PERF" -> planRepository.findById(refId)
                        .orElseThrow(() -> ApiException.notFound("性能场景不存在: " + refId));
                case "API" -> {
                    if (!apiCollectionRepository.existsById(refId)) {
                        throw ApiException.notFound("接口用例集合不存在: " + refId);
                    }
                }
                case "UI" -> {
                    if (!uiCaseRepository.existsById(refId)) {
                        throw ApiException.notFound("UI 用例不存在: " + refId);
                    }
                }
                default -> throw ApiException.badRequest("不支持的计划项类型: " + type);
            }
            testPlanItemRepository.save(TestPlanItem.builder()
                    .id(UUID.randomUUID().toString())
                    .testPlanId(tp.getId())
                    .itemType(type)
                    .refId(refId)
                    .seq(seq++)
                    .build());
        }
        return toResponse(tp);
    }

    /** 配置定时任务（仅 API / UI 计划）。 */
    @Transactional
    public TestPlanResponse schedule(String id, ScheduleRequest req) {
        TestPlan tp = findById(id);
        String type = planType(testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(id));
        if (req.enabled()) {
            if ("PERF".equals(type) || "EMPTY".equals(type)) {
                throw ApiException.badRequest("只有接口 / UI 类型的测试计划支持定时任务");
            }
            String cron = req.cron() == null ? "" : req.cron().trim().replaceAll("\\s+", " ");
            if (cron.isBlank()) {
                throw ApiException.badRequest("Cron 表达式不能为空");
            }
            try {
                CronSupport.parse(cron);
            } catch (Exception e) {
                throw ApiException.badRequest("Cron 表达式不合法: " + cron);
            }
            boolean hasApi = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(id).stream()
                    .anyMatch(i -> "API".equals(i.getItemType()));
            if (hasApi && (tp.getEnvironmentId() == null || tp.getEnvironmentId().isBlank())) {
                throw ApiException.badRequest("接口类计划需要先选择执行环境");
            }
            tp.setScheduleCron(cron);
            tp.setScheduleEnabled(true);
            tp.setLastTriggeredAt(Instant.now());
        } else {
            tp.setScheduleEnabled(false);
        }
        tp.setUpdatedAt(Instant.now());
        return toResponse(testPlanRepository.save(tp));
    }

    @Transactional
    public void delete(String id) {
        findById(id);
        testPlanItemRepository.deleteByTestPlanId(id);
        testPlanRepository.deleteById(id);
    }

    /** 执行测试计划：性能场景提交任务，接口集合立即执行，UI 用例触发 CI。 */
    public List<TaskResponse> run(String id, RunTestPlanRequest req) {
        TestPlan tp = findById(id);
        List<TestPlanItem> items = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(id);
        String envId = req.environmentId() != null && !req.environmentId().isBlank()
                ? req.environmentId() : tp.getEnvironmentId();
        boolean needEnv = items.stream()
                .anyMatch(i -> "API".equals(i.getItemType()) || "UI".equals(i.getItemType()));
        if (needEnv && (envId == null || envId.isBlank())) {
            throw ApiException.badRequest("接口 / UI 类计划需要先选择执行环境");
        }
        // 执行结果名称：测试计划名称 + 年月日时分秒（多场景时追加序号）
        String ts = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        String baseName = tp.getName() + "-" + ts;
        List<TaskResponse> tasks = new ArrayList<>();
        int i = 0;
        for (TestPlanItem item : items) {
            switch (item.getItemType()) {
                case "PERF" -> {
                    CreateRunRequest runReq = new CreateRunRequest(
                            baseName + " #" + (++i),
                            req.concurrency(), req.durationSeconds(), req.rampSeconds(),
                            req.loadModel(), null, null, null);
                    tasks.add(planService.run(item.getRefId(), runReq, tp.getId()));
                }
                case "API" -> apiTestingService.runCollection(item.getRefId(),
                        new RunCollectionRequest(envId));
                case "UI" -> uiTestingService.trigger(item.getRefId(), "PLAN", envId, null);
                default -> {
                    // 未知类型忽略
                }
            }
        }
        return tasks;
    }

    /** 定时器触发执行：仅处理 API / UI 项，使用计划自身的环境。 */
    public void runScheduled(TestPlan tp) {
        List<TestPlanItem> items = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(tp.getId());
        for (TestPlanItem item : items) {
            if ("API".equals(item.getItemType())) {
                apiTestingService.runCollection(item.getRefId(),
                        new RunCollectionRequest(tp.getEnvironmentId()));
            } else if ("UI".equals(item.getItemType())) {
                uiTestingService.trigger(item.getRefId(), "SCHEDULED", tp.getEnvironmentId(), null);
            }
        }
    }

    private TestPlan findById(String id) {
        return testPlanRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("测试计划不存在: " + id));
    }

    private TestPlanResponse toResponse(TestPlan tp) {
        List<TestPlanItem> items = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(tp.getId());
        return new TestPlanResponse(tp.getId(), tp.getName(), tp.getDescription(),
                planType(items), tp.getEnvironmentId(), items.size(),
                Boolean.TRUE.equals(tp.getScheduleEnabled()), tp.getScheduleCron(), tp.getLastTriggeredAt(),
                tp.getCreatedAt(), tp.getUpdatedAt());
    }

    /** 计划类型：PERF / API / UI / MIXED / EMPTY。 */
    private static String planType(List<TestPlanItem> items) {
        if (items.isEmpty()) {
            return "EMPTY";
        }
        boolean perf = false;
        boolean api = false;
        boolean ui = false;
        for (TestPlanItem item : items) {
            switch (item.getItemType()) {
                case "PERF" -> perf = true;
                case "API" -> api = true;
                case "UI" -> ui = true;
                default -> {
                }
            }
        }
        if (perf) {
            return "PERF";
        }
        if (api && ui) {
            return "MIXED";
        }
        return api ? "API" : "UI";
    }

    /** AI 分析：把该测试计划所有执行结果喂给 LLM（Kimi），凭证取凭证管理。 */
    public String analyzeWithAi(String id, String credentialId, List<String> taskIds) {
        TestPlanDetail detail = get(id);
        List<TestPlanResult> results = detail.taskResults();
        if (taskIds != null && !taskIds.isEmpty()) {
            java.util.Set<String> set = new java.util.HashSet<>(taskIds);
            results = results.stream().filter(r -> set.contains(r.taskId())).toList();
        }
        StringBuilder sb = new StringBuilder();
        sb.append("你是资深性能测试工程师。请用中文、300字内，分析以下测试计划「").append(detail.name())
                .append("」多次压测结果的趋势、瓶颈和优化建议。\n");
        if (results.isEmpty()) {
            sb.append("（暂无执行结果）\n");
        } else {
            int i = 1;
            for (TestPlanResult r : results) {
                sb.append(i++).append(". ").append(r.taskName())
                        .append(": 并发").append(r.concurrency())
                        .append(" RPS=").append(fmt(r.rps()))
                        .append(" p50=").append(fmt(r.p50())).append("ms")
                        .append(" p95=").append(fmt(r.p95())).append("ms")
                        .append(" 错误率=")
                        .append(r.errorRate() == null ? "-" : String.format("%.2f", r.errorRate() * 100)).append("%");
                if (r.errorCategories() != null && !r.errorCategories().isEmpty()) {
                    sb.append(" 错误:");
                    for (ErrorCategoryStat c : r.errorCategories()) {
                        sb.append(catShort(c.category())).append("=").append(c.count()).append(" ");
                    }
                }
                sb.append("\n");
            }
        }
        sb.append("\n请分3点简短回答：1)趋势 2)瓶颈 3)建议。");
        Credential cred = credentialRepository.findById(credentialId)
                .orElseThrow(() -> ApiException.notFound("凭证不存在: " + credentialId));
        if (cred.getEndpoint() == null || cred.getEndpoint().isBlank() || cred.getSecret() == null) {
            throw ApiException.badRequest("该凭证未配置 AI endpoint / api key");
        }
        String model = (cred.getModel() == null || cred.getModel().isBlank()) ? "moonshot-v1-8k" : cred.getModel();
        return aiService.chat(cred.getEndpoint(), cred.getSecret(), model, sb.toString());
    }

    private static String fmt(Double v) {
        return v == null ? "-" : String.format("%.1f", v);
    }

    private static String catShort(String c) {
        return switch (c) {
            case "CLIENT_4XX" -> "4xx";
            case "SERVER_5XX" -> "5xx";
            case "CONNECT_TIMEOUT" -> "连接超时";
            case "CONNECTION" -> "连接失败";
            case "RESPONSE_TIMEOUT" -> "响应超时";
            case "ASSERTION" -> "断言失败";
            default -> "其他";
        };
    }

    private TestPlanResult toResult(Task t) {
        Report r = reportRepository.findByTaskId(t.getId()).orElse(null);
        List<ErrorCategoryStat> categories = new ArrayList<>();
        if (r != null) {
            List<ErrorDetail> errs = reportService.getErrors(t.getId());
            Map<String, Long> byCat = new HashMap<>();
            long totalErr = 0;
            for (ErrorDetail e : errs) {
                String cat = e.category() == null ? "OTHER" : e.category();
                byCat.merge(cat, e.count(), Long::sum);
                totalErr += e.count();
            }
            for (Map.Entry<String, Long> en : byCat.entrySet()) {
                categories.add(new ErrorCategoryStat(en.getKey(), en.getValue(),
                        totalErr == 0 ? 0 : (double) en.getValue() / totalErr));
            }
            categories.sort((a, b) -> Long.compare(b.count(), a.count()));
        }
        return new TestPlanResult(t.getId(), t.getName(), t.getStatus().name(), t.getAssertionResult(),
                t.getConcurrency(), t.getDurationSeconds(), t.getCreatedAt(),
                r == null ? null : r.getTotalRequests(),
                r == null ? null : r.getRps(),
                r == null ? null : r.getMeanResponseTime(),
                r == null ? null : r.getP50(),
                r == null ? null : r.getP95(),
                r == null ? null : r.getP99(),
                r == null ? null : r.getErrorRate(),
                categories);
    }

    private TestPlanItemResponse toItemResponse(TestPlanItem item) {
        String refName = item.getRefId();
        switch (item.getItemType()) {
            case "PERF" -> refName = planRepository.findById(item.getRefId())
                    .map(Plan::getName).orElse(item.getRefId());
            case "API" -> refName = apiCollectionRepository.findById(item.getRefId())
                    .map(c -> c.getName()).orElse(item.getRefId());
            case "UI" -> refName = uiCaseRepository.findById(item.getRefId())
                    .map(c -> c.getName()).orElse(item.getRefId());
            default -> {
            }
        }
        return new TestPlanItemResponse(item.getId(), item.getItemType(), item.getRefId(),
                refName, item.getSeq());
    }
}
