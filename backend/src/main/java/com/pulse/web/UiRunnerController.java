package com.pulse.web;

import com.pulse.dto.UiRunnerDtos.CreateUiRunnerRequest;
import com.pulse.dto.UiRunnerDtos.UiRunnerResponse;
import com.pulse.service.UiRunnerService;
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
import org.springframework.web.bind.annotation.RestController;

/** UI Runner 管理。 */
@RestController
@RequestMapping("/api/ui-runners")
@RequiredArgsConstructor
public class UiRunnerController {

    private final UiRunnerService runnerService;

    @GetMapping
    public List<UiRunnerResponse> list() {
        return runnerService.list();
    }

    @PostMapping
    public UiRunnerResponse create(@Valid @RequestBody CreateUiRunnerRequest req) {
        return runnerService.create(req);
    }

    @PutMapping("/{id}")
    public UiRunnerResponse update(@PathVariable String id, @Valid @RequestBody CreateUiRunnerRequest req) {
        return runnerService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        runnerService.delete(id);
    }
}
