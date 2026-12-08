package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Plan;
import com.pulse.domain.Report;
import com.pulse.domain.Task;
import com.pulse.domain.TestPlan;
import com.pulse.domain.TestPlanItem;
import com.pulse.dto.PlanDtos.CreateRunRequest;
import com.pulse.dto.TaskDtos.TaskResponse;
import com.pulse.dto.TestPlanDtos.CreateTestPlanRequest;
import com.pulse.dto.TestPlanDtos.RunTestPlanRequest;
import com.pulse.dto.TestPlanDtos.TestPlanDetail;
import com.pulse.dto.TestPlanDtos.TestPlanItemResponse;
import com.pulse.dto.TestPlanDtos.TestPlanResponse;
import com.pulse.dto.TestPlanDtos.TestPlanResult;
import com.pulse.repository.PlanRepository;
import com.pulse.repository.ReportRepository;
import com.pulse.repository.TaskRepository;
import com.pulse.repository.TestPlanItemRepository;
import com.pulse.repository.TestPlanRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
    private final PlanService planService;
    private final TaskService taskService;

    public List<TestPlanResponse> list() {
        return testPlanRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public TestPlanDetail get(String id) {
        TestPlan tp = findById(id);
        List<TestPlanItemResponse> items = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(id).stream()
                .map(this::toItemResponse).toList();
        List<TestPlanResult> taskResults = taskRepository.findByTestPlanIdOrderByCreatedAtDesc(id).stream()
                .map(this::toResult).toList();
        return new TestPlanDetail(tp.getId(), tp.getName(), tp.getDescription(),
                tp.getCreatedAt(), tp.getUpdatedAt(), items, taskResults);
    }

    @Transactional
    public TestPlanResponse create(CreateTestPlanRequest req) {
        Instant now = Instant.now();
        TestPlan tp = testPlanRepository.save(TestPlan.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .createdAt(now)
                .updatedAt(now)
                .build());
        if (req.scenarioIds() != null) {
            int seq = 0;
            for (String sid : req.scenarioIds()) {
                planRepository.findById(sid)
                        .orElseThrow(() -> ApiException.notFound("性能场景不存在: " + sid));
                testPlanItemRepository.save(TestPlanItem.builder()
                        .id(UUID.randomUUID().toString())
                        .testPlanId(tp.getId())
                        .itemType("PERF")
                        .refId(sid)
                        .seq(seq++)
                        .build());
            }
        }
        return toResponse(tp);
    }

    @Transactional
    public void delete(String id) {
        findById(id);
        testPlanItemRepository.deleteByTestPlanId(id);
        testPlanRepository.deleteById(id);
    }

    /** 执行测试计划：用统一参数依次执行所有性能场景，返回每个场景提交的任务。 */
    public List<TaskResponse> run(String id, RunTestPlanRequest req) {
        TestPlan tp = findById(id);
        List<TestPlanItem> items = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(id);
        // 执行结果名称：测试计划名称 + 年月日时分秒（多场景时追加序号）
        String ts = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        String baseName = tp.getName() + "-" + ts;
        List<TaskResponse> tasks = new ArrayList<>();
        int i = 0;
        for (TestPlanItem item : items) {
            if (!"PERF".equals(item.getItemType())) {
                continue;
            }
            CreateRunRequest runReq = new CreateRunRequest(
                    baseName + " #" + (++i),
                    req.concurrency(), req.durationSeconds(), req.rampSeconds(),
                    req.loadModel(), null, null, null);
            tasks.add(planService.run(item.getRefId(), runReq, tp.getId()));
        }
        return tasks;
    }

    private TestPlan findById(String id) {
        return testPlanRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("测试计划不存在: " + id));
    }

    private TestPlanResponse toResponse(TestPlan tp) {
        int itemCount = testPlanItemRepository.findByTestPlanIdOrderBySeqAsc(tp.getId()).size();
        return new TestPlanResponse(tp.getId(), tp.getName(), tp.getDescription(),
                itemCount, tp.getCreatedAt(), tp.getUpdatedAt());
    }

    private TestPlanResult toResult(Task t) {
        Report r = reportRepository.findByTaskId(t.getId()).orElse(null);
        return new TestPlanResult(t.getId(), t.getName(), t.getStatus().name(), t.getAssertionResult(),
                t.getConcurrency(), t.getDurationSeconds(), t.getCreatedAt(),
                r == null ? null : r.getTotalRequests(),
                r == null ? null : r.getRps(),
                r == null ? null : r.getMeanResponseTime(),
                r == null ? null : r.getP50(),
                r == null ? null : r.getP95(),
                r == null ? null : r.getP99(),
                r == null ? null : r.getErrorRate());
    }

    private TestPlanItemResponse toItemResponse(TestPlanItem item) {
        String refName = item.getRefId();
        if ("PERF".equals(item.getItemType())) {
            refName = planRepository.findById(item.getRefId()).map(Plan::getName).orElse(item.getRefId());
        }
        return new TestPlanItemResponse(item.getId(), item.getItemType(), item.getRefId(),
                refName, item.getSeq());
    }
}
