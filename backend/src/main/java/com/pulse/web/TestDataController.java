package com.pulse.web;

import com.pulse.dto.TestDataDtos.CreateTestDataRequest;
import com.pulse.dto.TestDataDtos.TestDataDetail;
import com.pulse.dto.TestDataDtos.TestDataResponse;
import com.pulse.service.TestDataService;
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
@RequestMapping("/api/test-data")
@RequiredArgsConstructor
public class TestDataController {

    private final TestDataService testDataService;

    @GetMapping
    public List<TestDataResponse> list() {
        return testDataService.list();
    }

    @GetMapping("/{id}")
    public TestDataDetail get(@PathVariable String id) {
        return testDataService.get(id);
    }

    @PostMapping
    public TestDataResponse create(@Valid @RequestBody CreateTestDataRequest req) {
        return testDataService.create(req);
    }

    @PutMapping("/{id}")
    public TestDataResponse update(@PathVariable String id, @Valid @RequestBody CreateTestDataRequest req) {
        return testDataService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        testDataService.delete(id);
    }
}
