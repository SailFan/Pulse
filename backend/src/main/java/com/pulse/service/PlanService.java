package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Plan;
import com.pulse.domain.Report;
import com.pulse.domain.Task;
import com.pulse.domain.TaskStatus;
import com.pulse.dto.PlanDtos.CreatePlanRequest;
import com.pulse.dto.PlanDtos.CreateRunRequest;
import com.pulse.dto.PlanDtos.PlanDetail;
import com.pulse.dto.PlanDtos.PlanResponse;
import com.pulse.dto.PlanDtos.TrendPoint;
import com.pulse.dto.TaskDtos.SubmitTaskRequest;
import com.pulse.dto.TaskDtos.TaskResponse;
import com.pulse.domain.TestData;
import com.pulse.repository.EnvironmentRepository;
import com.pulse.repository.PlanRepository;
import com.pulse.repository.ReportRepository;
import com.pulse.repository.ScriptRepository;
import com.pulse.repository.TaskRepository;
import com.pulse.repository.TestDataRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PlanService {

    private final PlanRepository planRepository;
    private final ScriptRepository scriptRepository;
    private final EnvironmentRepository environmentRepository;
    private final TaskRepository taskRepository;
    private final ReportRepository reportRepository;
    private final TestDataRepository testDataRepository;
    private final TaskService taskService;

    public PlanResponse create(CreatePlanRequest req) {
        scriptRepository.findById(req.scriptId())
                .orElseThrow(() -> ApiException.notFound("脚本不存在: " + req.scriptId()));
        environmentRepository.findById(req.environmentId())
                .orElseThrow(() -> ApiException.notFound("环境不存在: " + req.environmentId()));
        Instant now = Instant.now();
        Plan plan = Plan.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .scriptId(req.scriptId())
                .environmentId(req.environmentId())
                .targetP95(req.targetP95())
                .targetErrorRate(req.targetErrorRate())
                .monitorBaseUrl(req.monitorBaseUrl())
                .monitorQueries(req.monitorQueries())
                .testDataId(req.testDataId())
                .status(Plan.Status.ACTIVE)
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toResponse(planRepository.save(plan));
    }

    public List<PlanResponse> list() {
        return planRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public PlanDetail get(String id) {
        Plan plan = planRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("计划不存在: " + id));
        List<TaskResponse> runs = taskRepository.findByPlanIdOrderByCreatedAtDesc(id)
                .stream().map(taskService::toResponse).toList();
        return new PlanDetail(plan.getId(), plan.getName(), plan.getDescription(),
                plan.getScriptId(), plan.getEnvironmentId(), plan.getStatus().name(),
                plan.getTargetP95(), plan.getTargetErrorRate(),
                plan.getMonitorBaseUrl(), plan.getMonitorQueries(),
                plan.getTestDataId(), testDataName(plan.getTestDataId()),
                plan.getCreatedAt(), plan.getUpdatedAt(), runs);
    }

    public List<TrendPoint> trend(String id) {
        planRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("计划不存在: " + id));
        List<TrendPoint> points = new ArrayList<>();
        for (Task t : taskRepository.findByPlanIdOrderByCreatedAtAsc(id)) {
            if (t.getStatus() != TaskStatus.SUCCESS) {
                continue;
            }
            Report r = reportRepository.findByTaskId(t.getId()).orElse(null);
            if (r == null) {
                continue;
            }
            points.add(new TrendPoint(
                    t.getId(), t.getName(), t.getCreatedAt(),
                    t.getConcurrency(), t.getDurationSeconds(), t.getRampSeconds(),
                    n(r.getMinResponseTime()), n(r.getMeanResponseTime()),
                    n(r.getP50()), n(r.getP90()), n(r.getP95()), n(r.getP99()), n(r.getMaxResponseTime()),
                    l(r.getTotalRequests()), l(r.getSuccessCount()), l(r.getErrorCount()),
                    n(r.getErrorRate()), n(r.getRps())));
        }
        return points;
    }

    /** 在计划下发起一次执行：脚本/环境/阈值继承计划，仅指定压力参数。 */
    public TaskResponse run(String id, CreateRunRequest req) {
        return run(id, req, null);
    }

    /** 带测试计划归属的执行（供跨类型测试计划编排调用）。 */
    public TaskResponse run(String id, CreateRunRequest req, String testPlanId) {
        Plan plan = planRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("计划不存在: " + id));
        SubmitTaskRequest submit = new SubmitTaskRequest(
                req.name(), plan.getScriptId(), plan.getEnvironmentId(),
                req.concurrency(), req.durationSeconds(), req.rampSeconds(), plan.getId(),
                plan.getTargetP95(), plan.getTargetErrorRate(),
                req.loadModel(), req.targetRps(), req.stepUsers(), req.stepDurationSeconds(),
                plan.getMonitorBaseUrl(), plan.getMonitorQueries(), plan.getTestDataId(), testPlanId);
        return taskService.submit(submit);
    }

    private PlanResponse toResponse(Plan plan) {
        int runCount = (int) taskRepository.countByPlanId(plan.getId());
        return new PlanResponse(plan.getId(), plan.getName(), plan.getDescription(),
                plan.getScriptId(), plan.getEnvironmentId(), plan.getStatus().name(),
                plan.getTargetP95(), plan.getTargetErrorRate(),
                plan.getMonitorBaseUrl(), plan.getMonitorQueries(),
                plan.getTestDataId(), testDataName(plan.getTestDataId()),
                runCount, plan.getCreatedAt(), plan.getUpdatedAt());
    }

    private String testDataName(String testDataId) {
        if (testDataId == null || testDataId.isBlank()) {
            return null;
        }
        return testDataRepository.findById(testDataId).map(TestData::getName).orElse(null);
    }

    private static double n(Double v) {
        return v == null ? 0 : v;
    }

    private static long l(Long v) {
        return v == null ? 0 : v;
    }
}
