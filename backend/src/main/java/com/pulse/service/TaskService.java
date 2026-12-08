package com.pulse.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.pulse.common.ApiException;
import com.pulse.domain.Credential;
import com.pulse.domain.Environment;
import com.pulse.domain.Script;
import com.pulse.domain.Task;
import com.pulse.domain.TaskStatus;
import com.pulse.domain.TestData;
import com.pulse.dto.TaskDtos.SubmitTaskRequest;
import com.pulse.dto.TaskDtos.TaskResponse;
import com.pulse.executor.ExecutionResult;
import com.pulse.executor.ExecutorRouter;
import com.pulse.executor.RunContext;
import com.pulse.executor.RunRequest;
import com.pulse.repository.CredentialRepository;
import com.pulse.repository.EnvironmentRepository;
import com.pulse.repository.ScriptRepository;
import com.pulse.repository.TaskRepository;
import com.pulse.repository.TestDataRepository;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final ScriptRepository scriptRepository;
    private final EnvironmentRepository environmentRepository;
    private final LogService logService;
    private final ReportService reportService;
    private final ExecutorRouter executorRouter;
    private final MonitorCollector monitorCollector;
    private final CredentialRepository credentialRepository;
    private final TestDataRepository testDataRepository;
    private final ObjectMapper objectMapper;

    private final ExecutorService workerPool = Executors.newFixedThreadPool(4);
    private final Map<String, RunContext> runContexts = new ConcurrentHashMap<>();

    public TaskResponse submit(SubmitTaskRequest req) {
        Script script = scriptRepository.findById(req.scriptId())
                .orElseThrow(() -> ApiException.notFound("脚本不存在: " + req.scriptId()));
        Environment env = environmentRepository.findById(req.environmentId())
                .orElseThrow(() -> ApiException.notFound("环境不存在: " + req.environmentId()));

        Task task = Task.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .scriptId(script.getId())
                .environmentId(env.getId())
                .planId(req.planId())
                .scriptVersion(script.getCurrentVersion())
                .targetP95(req.targetP95())
                .targetErrorRate(req.targetErrorRate())
                .loadModel(req.loadModel())
                .targetRps(req.targetRps())
                .stepUsers(req.stepUsers())
                .stepDurationSeconds(req.stepDurationSeconds())
                .monitorBaseUrl(req.monitorBaseUrl())
                .monitorQueries(req.monitorQueries())
                .testDataId(req.testDataId())
                .testPlanId(req.testPlanId())
                .status(TaskStatus.PENDING)
                .concurrency(req.concurrency())
                .durationSeconds(req.durationSeconds())
                .rampSeconds(req.rampSeconds())
                .progress(0)
                .createdAt(Instant.now())
                .build();
        task = taskRepository.save(task);

        final String taskId = task.getId();
        workerPool.submit(() -> runTask(taskId, script, env));
        return toResponse(task);
    }

    public List<TaskResponse> list() {
        return taskRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public TaskResponse get(String id) {
        return toResponse(taskRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("任务不存在: " + id)));
    }

    public String logs(String id, int tail) {
        return tail > 0 ? logService.tail(id, tail) : logService.get(id);
    }

    @Transactional
    public void delete(String taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> ApiException.notFound("任务不存在: " + taskId));
        reportService.deleteByTaskId(taskId);
        taskRepository.delete(task);
    }

    public TaskResponse stop(String id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("任务不存在: " + id));
        RunContext ctx = runContexts.get(id);
        if (ctx != null) {
            ctx.requestStop();
        } else if (task.getStatus() == TaskStatus.PENDING || task.getStatus() == TaskStatus.PREPARING) {
            task.setStatus(TaskStatus.CANCELED);
            task.setFailureReason("手动取消");
            task.setFinishedAt(Instant.now());
            taskRepository.save(task);
        }
        return toResponse(taskRepository.findById(id).orElse(task));
    }

    private void runTask(String taskId, Script script, Environment env) {
        Task task = taskRepository.findById(taskId).orElseThrow();
        RunContext ctx = new RunContext(
                line -> logService.append(taskId, line),
                pct -> updateProgress(taskId, pct));
        runContexts.put(taskId, ctx);

        try {
            task.setStatus(TaskStatus.PREPARING);
            taskRepository.save(task);
            ctx.log("准备中：加载脚本「" + script.getName() + "」(" + script.getLang() + ")"
                    + "，目标环境 " + env.getName() + " -> " + env.getBaseUrl());

            task.setStatus(TaskStatus.RUNNING);
            task.setStartedAt(Instant.now());
            taskRepository.save(task);

            String headers = buildHeaders(env);
            String testDataContent = null;
            String testDataFormat = null;
            // 计划/任务指定的数据优先；未指定时回退到脚本级绑定
            String effectiveDataId = task.getTestDataId();
            boolean fromScript = false;
            if (effectiveDataId == null || effectiveDataId.isBlank()) {
                effectiveDataId = script.getTestDataId();
                fromScript = true;
            }
            if (effectiveDataId != null && !effectiveDataId.isBlank()) {
                TestData td = testDataRepository.findById(effectiveDataId).orElse(null);
                if (td != null) {
                    testDataContent = td.getContent();
                    testDataFormat = td.getDataType();
                    ctx.log("已加载测试数据「" + td.getName() + "」用于参数化"
                            + (fromScript ? "（脚本绑定）" : "（计划指定）") + "。");
                }
            }
            RunRequest runReq = new RunRequest(taskId, script.getContent(), script.getLang().name(),
                    env.getBaseUrl(), headers, env.getConnectTimeoutMs(), env.getReadTimeoutMs(),
                    task.getLoadModel(), task.getConcurrency(), task.getDurationSeconds(), task.getRampSeconds(),
                    task.getTargetRps(), task.getStepUsers(), task.getStepDurationSeconds(),
                    testDataContent, testDataFormat, script.getFeederStrategy());

            AtomicBoolean monitorStop = new AtomicBoolean(false);
            Thread monitorThread = monitorCollector.start(taskId, task.getMonitorBaseUrl(),
                    task.getMonitorQueries(), monitorStop);
            ExecutionResult result;
            try {
                result = executorRouter.execute(runReq, ctx);
            } finally {
                monitorStop.set(true);
                if (monitorThread != null) {
                    try {
                        monitorThread.join(2000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }

            if (ctx.isStopRequested()) {
                task.setStatus(TaskStatus.CANCELED);
                task.setFailureReason("手动取消");
            } else if (!result.success()) {
                task.setStatus(TaskStatus.FAILED);
                task.setFailureReason(result.failureReason());
            } else {
                task.setStatus(TaskStatus.SUCCESS);
                reportService.save(taskId, result.metrics(), result.reportHtml(), result.samples(),
                        result.systemMetrics(), result.errors(), result.errorTimeSeries());
                evaluateAssertions(task, result.metrics());
                ctx.log("任务完成，报告已生成。");
            }
        } catch (Exception e) {
            task.setStatus(TaskStatus.FAILED);
            task.setFailureReason("执行异常: " + e.getMessage());
            ctx.log("执行异常: " + e.getMessage());
        } finally {
            task.setFinishedAt(Instant.now());
            task.setProgress(100);
            taskRepository.save(task);
            runContexts.remove(taskId);
        }
    }

    /** 合并环境自定义头 + 凭证认证头。 */
    private String buildHeaders(Environment env) {
        String base = env.getHeaders();
        if (env.getCredentialId() == null || env.getCredentialId().isBlank()) {
            return base;
        }
        Credential cred = credentialRepository.findById(env.getCredentialId()).orElse(null);
        if (cred == null) {
            return base;
        }
        String[] auth = authHeader(cred);
        return auth == null ? base : mergeHeader(base, auth[0], auth[1]);
    }

    private String[] authHeader(Credential c) {
        String type = c.getCredentialType() == null ? "" : c.getCredentialType();
        String secret = c.getSecret() == null ? "" : c.getSecret();
        return switch (type) {
            case "BASIC" -> new String[]{"Authorization", "Basic " + Base64.getEncoder()
                    .encodeToString(((c.getUsername() == null ? "" : c.getUsername()) + ":" + secret)
                            .getBytes(StandardCharsets.UTF_8))};
            case "TOKEN" -> new String[]{"Authorization", "Bearer " + secret};
            case "APIKEY" -> new String[]{"X-API-Key", secret};
            default -> null;
        };
    }

    private String mergeHeader(String baseHeaders, String name, String value) {
        try {
            ObjectNode node = (baseHeaders == null || baseHeaders.isBlank())
                    ? objectMapper.createObjectNode()
                    : (ObjectNode) objectMapper.readTree(baseHeaders);
            node.put(name, value);
            return objectMapper.writeValueAsString(node);
        } catch (Exception e) {
            return baseHeaders;
        }
    }

    private void updateProgress(String taskId, int pct) {
        taskRepository.findById(taskId).ifPresent(t -> {
            if (t.getProgress() != pct) {
                t.setProgress(pct);
                taskRepository.save(t);
            }
        });
    }

    /** 执行成功后，按阈值快照判定 PASS / FAIL（无阈值则不判定）。 */
    private void evaluateAssertions(Task task, ExecutionResult.Metrics m) {
        if (task.getTargetP95() == null && task.getTargetErrorRate() == null) {
            return;
        }
        List<String> violations = new ArrayList<>();
        if (task.getTargetP95() != null && m.p95() > task.getTargetP95()) {
            violations.add(String.format("p95 %.1fms > 阈值 %.1fms", m.p95(), task.getTargetP95()));
        }
        if (task.getTargetErrorRate() != null && m.errorRate() > task.getTargetErrorRate()) {
            violations.add(String.format("错误率 %.2f%% > 阈值 %.2f%%",
                    m.errorRate() * 100, task.getTargetErrorRate() * 100));
        }
        if (violations.isEmpty()) {
            task.setAssertionResult("PASS");
            task.setAssertionSummary("全部达标");
        } else {
            task.setAssertionResult("FAIL");
            task.setAssertionSummary("未达标: " + String.join("；", violations));
        }
    }

    public TaskResponse toResponse(Task t) {
        return new TaskResponse(t.getId(), t.getName(), t.getStatus().name(),
                t.getScriptId(), t.getEnvironmentId(), t.getConcurrency(),
                t.getDurationSeconds(), t.getRampSeconds(), t.getProgress(),
                t.getFailureReason(), t.getCreatedAt(), t.getStartedAt(), t.getFinishedAt(),
                t.getPlanId(), t.getScriptVersion(), t.getTargetP95(), t.getTargetErrorRate(),
                t.getAssertionResult(), t.getAssertionSummary(),
                t.getLoadModel(), t.getTargetRps(), t.getStepUsers(), t.getStepDurationSeconds(),
                t.getMonitorBaseUrl(), t.getMonitorQueries(), t.getTestDataId(), t.getTestPlanId());
    }

    @PreDestroy
    public void shutdown() {
        workerPool.shutdownNow();
    }
}
