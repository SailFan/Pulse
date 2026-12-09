package com.pulse.web;

import com.pulse.dto.ApiTestingDtos.ApiCallResult;
import com.pulse.dto.ApiTestingDtos.ApiDefinitionRequest;
import com.pulse.dto.ApiTestingDtos.ApiDefinitionResponse;
import com.pulse.dto.ApiTestingDtos.ImportRequest;
import com.pulse.dto.ApiTestingDtos.ImportResult;
import com.pulse.dto.ApiTestingDtos.PerfGenerateRequest;
import com.pulse.dto.ApiTestingDtos.PerfGenerateResponse;
import com.pulse.service.ApiTestingService;
import com.pulse.service.PerfScenarioService;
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

/** 接口管理（类 Postman 的接口定义 CRUD + 调试）。 */
@RestController
@RequestMapping("/api/api-defs")
@RequiredArgsConstructor
public class ApiDefinitionController {

    private final ApiTestingService service;
    private final PerfScenarioService perfScenarioService;

    @GetMapping
    public List<ApiDefinitionResponse> list() {
        return service.listDefinitions();
    }

    @GetMapping("/{id}")
    public ApiDefinitionResponse get(@PathVariable String id) {
        return service.getDefinition(id);
    }

    @PostMapping
    public ApiDefinitionResponse create(@Valid @RequestBody ApiDefinitionRequest req) {
        return service.createDefinition(req);
    }

    @PutMapping("/{id}")
    public ApiDefinitionResponse update(@PathVariable String id, @Valid @RequestBody ApiDefinitionRequest req) {
        return service.updateDefinition(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        service.deleteDefinition(id);
    }

    /** 在线调试：用指定环境发一次真实请求，不落库。 */
    @PostMapping("/{id}/debug")
    public ApiCallResult debug(@PathVariable String id, @RequestParam(required = false) String environmentId) {
        return service.debug(id, environmentId);
    }

    /** 由接口生成 Gatling 脚本并自动创建性能场景。 */
    @PostMapping("/{id}/perf-scenario")
    public PerfGenerateResponse generatePerfScenario(@PathVariable String id,
                                                     @RequestBody PerfGenerateRequest req) {
        return perfScenarioService.generate(id, req);
    }

    /** 导入 Postman / OpenAPI 3 / Swagger 2（JSON 或 YAML）。 */
    @PostMapping("/import")
    public ImportResult importApis(@RequestBody ImportRequest req) {
        return service.importApis(req);
    }
}
