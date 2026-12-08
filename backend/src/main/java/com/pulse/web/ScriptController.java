package com.pulse.web;

import com.pulse.dto.ScriptDtos.BindDataRequest;
import com.pulse.dto.ScriptDtos.CreateScriptRequest;
import com.pulse.dto.ScriptDtos.CreateVersionRequest;
import com.pulse.dto.ScriptDtos.ScriptDetail;
import com.pulse.dto.ScriptDtos.ScriptResponse;
import com.pulse.dto.ScriptDtos.ScriptVersionDetail;
import com.pulse.dto.ScriptDtos.ScriptVersionResponse;
import com.pulse.service.ScriptService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scripts")
@RequiredArgsConstructor
public class ScriptController {

    private final ScriptService scriptService;

    @GetMapping
    public List<ScriptResponse> list() {
        return scriptService.list();
    }

    @GetMapping("/{id}")
    public ScriptDetail get(@PathVariable String id) {
        return scriptService.get(id);
    }

    @PostMapping
    public ScriptResponse create(@Valid @RequestBody CreateScriptRequest req) {
        return scriptService.create(req);
    }

    @PostMapping("/{id}/versions")
    public ScriptResponse createVersion(@PathVariable String id, @Valid @RequestBody CreateVersionRequest req) {
        return scriptService.createVersion(id, req);
    }

    /** 绑定/解绑脚本级测试数据（脚本级默认值，计划/任务可覆盖）。 */
    @PutMapping("/{id}/binding")
    public ScriptResponse bindData(@PathVariable String id, @RequestBody BindDataRequest req) {
        return scriptService.bindData(id, req);
    }

    @GetMapping("/{id}/versions")
    public List<ScriptVersionResponse> listVersions(@PathVariable String id) {
        return scriptService.listVersions(id);
    }

    @GetMapping("/{id}/versions/{version}")
    public ScriptVersionDetail getVersion(@PathVariable String id, @PathVariable int version) {
        return scriptService.getVersion(id, version);
    }
}
