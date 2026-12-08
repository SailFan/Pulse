package com.pulse.web;

import com.pulse.dto.InjectorDtos.CreateInjectorRequest;
import com.pulse.dto.InjectorDtos.InjectorResponse;
import com.pulse.service.InjectorService;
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
@RequestMapping("/api/injectors")
@RequiredArgsConstructor
public class InjectorController {

    private final InjectorService injectorService;

    @GetMapping
    public List<InjectorResponse> list() {
        return injectorService.list();
    }

    @PostMapping
    public InjectorResponse create(@Valid @RequestBody CreateInjectorRequest req) {
        return injectorService.create(req);
    }

    @PutMapping("/{id}")
    public InjectorResponse update(@PathVariable String id, @Valid @RequestBody CreateInjectorRequest req) {
        return injectorService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        injectorService.delete(id);
    }
}
