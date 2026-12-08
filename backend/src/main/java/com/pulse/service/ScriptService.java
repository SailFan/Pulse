package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Script;
import com.pulse.domain.ScriptVersion;
import com.pulse.dto.ScriptDtos.CreateScriptRequest;
import com.pulse.dto.ScriptDtos.CreateVersionRequest;
import com.pulse.dto.ScriptDtos.ScriptDetail;
import com.pulse.dto.ScriptDtos.ScriptResponse;
import com.pulse.dto.ScriptDtos.ScriptVersionDetail;
import com.pulse.dto.ScriptDtos.ScriptVersionResponse;
import com.pulse.repository.ScriptRepository;
import com.pulse.repository.ScriptVersionRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ScriptService {

    private final ScriptRepository scriptRepository;
    private final ScriptVersionRepository scriptVersionRepository;

    public List<ScriptResponse> list() {
        return scriptRepository.findAll().stream().map(this::toResponse).toList();
    }

    public ScriptDetail get(String id) {
        Script s = scriptRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("脚本不存在: " + id));
        return new ScriptDetail(s.getId(), s.getName(), s.getDescription(),
                s.getLang().name(), s.getContent(), currentVersion(s),
                s.getCreatedAt(), s.getUpdatedAt());
    }

    @Transactional
    public ScriptResponse create(CreateScriptRequest req) {
        Script.Lang lang;
        try {
            lang = Script.Lang.valueOf(req.lang().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("不支持的脚本语言: " + req.lang());
        }
        Instant now = Instant.now();
        Script s = Script.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .lang(lang)
                .content(req.content())
                .currentVersion(1)
                .createdAt(now)
                .updatedAt(now)
                .build();
        s = scriptRepository.save(s);
        scriptVersionRepository.save(ScriptVersion.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(s.getId())
                .version(1)
                .content(s.getContent())
                .changeNote("初始版本")
                .createdAt(now)
                .build());
        return toResponse(s);
    }

    /** 基于当前脚本创建新版本（更新内容），返回更新后的脚本。 */
    @Transactional
    public ScriptResponse createVersion(String id, CreateVersionRequest req) {
        Script s = scriptRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("脚本不存在: " + id));
        Instant now = Instant.now();
        int current = currentVersion(s);
        // 兼容老数据：若当前版本尚无快照记录，先补一条
        if (scriptVersionRepository.findByScriptIdAndVersion(s.getId(), current).isEmpty()) {
            scriptVersionRepository.save(ScriptVersion.builder()
                    .id(UUID.randomUUID().toString())
                    .scriptId(s.getId())
                    .version(current)
                    .content(s.getContent())
                    .changeNote("初始版本")
                    .createdAt(now)
                    .build());
        }
        int next = current + 1;
        s.setContent(req.content());
        s.setCurrentVersion(next);
        s.setUpdatedAt(now);
        s = scriptRepository.save(s);
        scriptVersionRepository.save(ScriptVersion.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(s.getId())
                .version(next)
                .content(req.content())
                .changeNote(req.changeNote())
                .createdAt(now)
                .build());
        return toResponse(s);
    }

    public List<ScriptVersionResponse> listVersions(String id) {
        scriptRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("脚本不存在: " + id));
        return scriptVersionRepository.findByScriptIdOrderByVersionDesc(id).stream()
                .map(v -> new ScriptVersionResponse(v.getScriptId(), v.getVersion(),
                        v.getChangeNote(), v.getContent().length(), v.getCreatedAt()))
                .toList();
    }

    public ScriptVersionDetail getVersion(String id, int version) {
        ScriptVersion v = scriptVersionRepository.findByScriptIdAndVersion(id, version)
                .orElseThrow(() -> ApiException.notFound("脚本版本不存在: " + id + " v" + version));
        return new ScriptVersionDetail(v.getScriptId(), v.getVersion(), v.getContent(),
                v.getChangeNote(), v.getCreatedAt());
    }

    private static int currentVersion(Script s) {
        return s.getCurrentVersion() == null ? 1 : s.getCurrentVersion();
    }

    private ScriptResponse toResponse(Script s) {
        return new ScriptResponse(s.getId(), s.getName(), s.getDescription(),
                s.getLang().name(), currentVersion(s), s.getCreatedAt(), s.getUpdatedAt(),
                s.getContent().length());
    }
}
