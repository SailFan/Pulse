package com.pulse.web;

import com.pulse.dto.EnvironmentDtos.CreateEnvironmentRequest;
import com.pulse.dto.EnvironmentDtos.EnvironmentResponse;
import com.pulse.service.EnvironmentService;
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

@RestController
@RequestMapping("/api/environments")
@RequiredArgsConstructor
public class EnvironmentController {

    private final EnvironmentService environmentService;

    @GetMapping
    public List<EnvironmentResponse> list() {
        return environmentService.list();
    }

    @PostMapping
    public EnvironmentResponse create(@Valid @RequestBody CreateEnvironmentRequest req) {
        return environmentService.create(req);
    }

    @PutMapping("/{id}")
    public EnvironmentResponse update(@PathVariable String id, @Valid @RequestBody CreateEnvironmentRequest req) {
        return environmentService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        environmentService.delete(id);
    }
}
