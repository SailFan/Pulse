package com.pulse.web;

import com.pulse.dto.UiTestingDtos.TriggerUiRequest;
import com.pulse.dto.UiTestingDtos.UiCaseRequest;
import com.pulse.dto.UiTestingDtos.UiCaseResponse;
import com.pulse.dto.UiTestingDtos.UiDebugRequest;
import com.pulse.dto.UiTestingDtos.UiDebugResponse;
import com.pulse.dto.UiTestingDtos.UiRunCallbackRequest;
import com.pulse.dto.UiTestingDtos.UiRunResponse;
import com.pulse.service.UiTestingService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** UI 测试用例 + 触发/回调。 */
@RestController
@RequestMapping("/api/ui-cases")
@RequiredArgsConstructor
public class UiCaseController {

    private final UiTestingService service;

    @GetMapping
    public List<UiCaseResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public UiCaseResponse get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping
    public UiCaseResponse create(@Valid @RequestBody UiCaseRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public UiCaseResponse update(@PathVariable String id, @Valid @RequestBody UiCaseRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        service.delete(id);
    }

    /** 编辑时试运行：直接调用 Runner，返回每步结果和截图。 */
    @PostMapping("/debug")
    public UiDebugResponse debug(@RequestBody UiDebugRequest req) {
        return service.debug(req.browser(), req.steps(), req.variables(), req.baseUrl(), req.runnerId());
    }

    @PostMapping("/{id}/trigger")
    public UiRunResponse trigger(@PathVariable String id,
                                 @RequestBody(required = false) TriggerUiRequest req) {        return service.trigger(id,
                req == null ? "MANUAL" : req.triggerType(),
                req == null ? null : req.environmentId(),
                req == null ? null : req.runnerId());
    }

    @GetMapping("/runs")
    public List<UiRunResponse> runs(@RequestParam(required = false) String caseId) {
        return service.listRuns(caseId);
    }
}
