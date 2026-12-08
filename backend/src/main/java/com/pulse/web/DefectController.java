package com.pulse.web;

import com.pulse.dto.DefectDtos.CreateDefectRequest;
import com.pulse.dto.DefectDtos.DefectResponse;
import com.pulse.service.DefectService;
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
@RequestMapping("/api/defects")
@RequiredArgsConstructor
public class DefectController {

    private final DefectService defectService;

    @GetMapping
    public List<DefectResponse> list() {
        return defectService.list();
    }

    @PostMapping
    public DefectResponse create(@Valid @RequestBody CreateDefectRequest req) {
        return defectService.create(req);
    }

    @PutMapping("/{id}")
    public DefectResponse update(@PathVariable String id, @Valid @RequestBody CreateDefectRequest req) {
        return defectService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        defectService.delete(id);
    }
}
