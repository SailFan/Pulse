package com.pulse.web;

import com.pulse.dto.UiTestingDtos.UiRunCallbackRequest;
import com.pulse.dto.UiTestingDtos.UiRunResponse;
import com.pulse.service.UiTestingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CI 回调入口：/api/ui-runs/{runId}/callback。 */
@RestController
@RequestMapping("/api/ui-runs")
@RequiredArgsConstructor
public class UiRunCallbackController {

    private final UiTestingService service;

    @PostMapping("/{runId}/callback")
    public UiRunResponse callback(@PathVariable String runId, @RequestBody UiRunCallbackRequest req) {
        return service.callback(runId, req);
    }
}
