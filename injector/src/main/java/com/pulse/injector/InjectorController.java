package com.pulse.injector;

import com.pulse.injector.dto.RunDtos.RunReport;
import com.pulse.injector.dto.RunDtos.RunRequest;
import com.pulse.injector.dto.RunDtos.RunStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/run")
@RequiredArgsConstructor
public class InjectorController {

    private final RunManager runManager;

    @PostMapping
    public RunStatus start(@RequestBody RunRequest req) {
        return runManager.start(req);
    }

    @GetMapping("/{runId}")
    public RunStatus status(@PathVariable String runId) {
        return runManager.status(runId);
    }

    @PostMapping("/{runId}/stop")
    public ResponseEntity<Void> stop(@PathVariable String runId) {
        runManager.stop(runId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{runId}/report")
    public RunReport report(@PathVariable String runId) {
        return runManager.report(runId);
    }
}
