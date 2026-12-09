package com.pulse.web;

import com.pulse.dto.ApiTestingDtos.DirectoryRequest;
import com.pulse.dto.ApiTestingDtos.DirectoryResponse;
import com.pulse.dto.ApiTestingDtos.ServiceEnvRequest;
import com.pulse.dto.ApiTestingDtos.ServiceEnvResponse;
import com.pulse.dto.ApiTestingDtos.ServiceRequest;
import com.pulse.dto.ApiTestingDtos.ServiceResponse;
import com.pulse.service.ApiTestingService;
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

/** 服务、目录、服务环境配置（接口的一级/二级归类与公共配置）。 */
@RestController
@RequestMapping("/api/api-services")
@RequiredArgsConstructor
public class ApiServiceController {

    private final ApiTestingService service;

    @GetMapping
    public List<ServiceResponse> list() {
        return service.listServices();
    }

    @PostMapping
    public ServiceResponse create(@Valid @RequestBody ServiceRequest req) {
        return service.createService(req);
    }

    @PutMapping("/{id}")
    public ServiceResponse update(@PathVariable String id, @Valid @RequestBody ServiceRequest req) {
        return service.updateService(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        service.deleteService(id);
    }

    @GetMapping("/{id}/directories")
    public List<DirectoryResponse> directories(@PathVariable String id) {
        return service.listDirectories(id);
    }

    @PostMapping("/{id}/directories")
    public DirectoryResponse createDirectory(@PathVariable String id, @Valid @RequestBody DirectoryRequest req) {
        return service.createDirectory(id, req);
    }

    @PutMapping("/directories/{directoryId}")
    public DirectoryResponse updateDirectory(@PathVariable String directoryId,
                                             @Valid @RequestBody DirectoryRequest req) {
        return service.updateDirectory(directoryId, req);
    }

    @DeleteMapping("/directories/{directoryId}")
    public void deleteDirectory(@PathVariable String directoryId) {
        service.deleteDirectory(directoryId);
    }

    @GetMapping("/{id}/envs")
    public List<ServiceEnvResponse> envs(@PathVariable String id) {
        return service.listServiceEnvs(id);
    }

    @PostMapping("/{id}/envs")
    public ServiceEnvResponse upsertEnv(@PathVariable String id, @Valid @RequestBody ServiceEnvRequest req) {
        return service.upsertServiceEnv(id, req);
    }

    @DeleteMapping("/envs/{envConfigId}")
    public void deleteEnv(@PathVariable String envConfigId) {
        service.deleteServiceEnv(envConfigId);
    }
}
