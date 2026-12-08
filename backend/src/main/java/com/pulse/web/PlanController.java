package com.pulse.web;

import com.pulse.dto.PlanDtos.CreatePlanRequest;
import com.pulse.dto.PlanDtos.CreateRunRequest;
import com.pulse.dto.PlanDtos.PlanDetail;
import com.pulse.dto.PlanDtos.PlanResponse;
import com.pulse.dto.PlanDtos.TrendPoint;
import com.pulse.dto.TaskDtos.TaskResponse;
import com.pulse.service.PlanService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plans")
@RequiredArgsConstructor
public class PlanController {

    private final PlanService planService;

    @GetMapping
    public List<PlanResponse> list() {
        return planService.list();
    }

    @PostMapping
    public PlanResponse create(@Valid @RequestBody CreatePlanRequest req) {
        return planService.create(req);
    }

    @GetMapping("/{id}")
    public PlanDetail get(@PathVariable String id) {
        return planService.get(id);
    }

    @GetMapping("/{id}/trend")
    public List<TrendPoint> trend(@PathVariable String id) {
        return planService.trend(id);
    }

    @PostMapping("/{id}/runs")
    public TaskResponse run(@PathVariable String id, @Valid @RequestBody CreateRunRequest req) {
        return planService.run(id, req);
    }
}
