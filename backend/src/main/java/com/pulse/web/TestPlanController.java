package com.pulse.web;

import com.pulse.dto.TaskDtos.TaskResponse;
import com.pulse.dto.TestPlanDtos.CreateTestPlanRequest;
import com.pulse.dto.TestPlanDtos.RunTestPlanRequest;
import com.pulse.dto.TestPlanDtos.ScheduleRequest;
import com.pulse.dto.TestPlanDtos.TestPlanDetail;
import com.pulse.dto.TestPlanDtos.TestPlanResponse;
import com.pulse.service.TestPlanService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/test-plans")
@RequiredArgsConstructor
public class TestPlanController {

    private final TestPlanService testPlanService;

    @GetMapping
    public List<TestPlanResponse> list() {
        return testPlanService.list();
    }

    @GetMapping("/{id}")
    public TestPlanDetail get(@PathVariable String id) {
        return testPlanService.get(id);
    }

    @PostMapping
    public TestPlanResponse create(@Valid @RequestBody CreateTestPlanRequest req) {
        return testPlanService.create(req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        testPlanService.delete(id);
    }

    @PostMapping("/{id}/run")
    public List<TaskResponse> run(@PathVariable String id, @Valid @RequestBody RunTestPlanRequest req) {
        return testPlanService.run(id, req);
    }

    /** 配置定时任务：仅接口 / UI 类型计划可用。 */
    @PutMapping("/{id}/schedule")
    public TestPlanResponse schedule(@PathVariable String id, @RequestBody ScheduleRequest req) {
        return testPlanService.schedule(id, req);
    }

    @PostMapping("/{id}/ai-analyze")
    @SuppressWarnings("unchecked")
    public Map<String, String> aiAnalyze(@PathVariable String id, @RequestBody Map<String, Object> body) {
        String credentialId = body.get("credentialId") == null ? null : String.valueOf(body.get("credentialId"));
        List<String> taskIds = (List<String>) body.get("taskIds");
        return Map.of("analysis", testPlanService.analyzeWithAi(id, credentialId, taskIds));
    }
}
