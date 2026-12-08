package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Script;
import com.pulse.domain.ScriptVersion;
import com.pulse.domain.TestData;
import com.pulse.dto.ScriptDtos.BindDataRequest;
import com.pulse.dto.ScriptDtos.CreateScriptRequest;
import com.pulse.dto.ScriptDtos.CreateVersionRequest;
import com.pulse.dto.ScriptDtos.ScriptDetail;
import com.pulse.dto.ScriptDtos.ScriptResponse;
import com.pulse.dto.ScriptDtos.ScriptVersionDetail;
import com.pulse.dto.ScriptDtos.ScriptVersionResponse;
import com.pulse.repository.ScriptRepository;
import com.pulse.repository.ScriptVersionRepository;
import com.pulse.repository.TestDataRepository;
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
    private final TestDataRepository testDataRepository;

    /** 取数策略白名单，默认 CIRCULAR。 */
    private static final java.util.Set<String> STRATEGIES =
            java.util.Set.of("QUEUE", "CIRCULAR", "RANDOM", "SHUFFLE");

    public List<ScriptResponse> list() {
        return scriptRepository.findAll().stream().map(this::toResponse).toList();
    }

    public ScriptDetail get(String id) {
        Script s = scriptRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("脚本不存在: " + id));
        return new ScriptDetail(s.getId(), s.getName(), s.getDescription(),
                s.getLang().name(), s.getContent(), currentVersion(s),
                s.getCreatedAt(), s.getUpdatedAt(),
                s.getTestDataId(), testDataName(s.getTestDataId()), strategy(s.getFeederStrategy()));
    }

    /** 绑定或解绑脚本级测试数据。testDataId 为空表示解绑。 */
    @Transactional
    public ScriptResponse bindData(String id, BindDataRequest req) {
        Script s = scriptRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("脚本不存在: " + id));
        String rawDataId = req.testDataId();
        String dataId = (rawDataId == null || rawDataId.isBlank()) ? null : rawDataId;
        if (dataId != null) {
            TestData td = testDataRepository.findById(dataId)
                    .orElseThrow(() -> ApiException.badRequest("测试数据不存在: " + dataId));
            if (!"CSV".equalsIgnoreCase(td.getDataType()) && !"JSON".equalsIgnoreCase(td.getDataType())) {
                throw ApiException.badRequest("仅支持绑定 CSV / JSON 测试数据");
            }
        }
        String strategy = req.feederStrategy();
        if (strategy != null && !strategy.isBlank()) {
            strategy = strategy.trim().toUpperCase();
            if (!STRATEGIES.contains(strategy)) {
                throw ApiException.badRequest("不支持的取数策略: " + req.feederStrategy());
            }
        } else {
            strategy = "CIRCULAR";
        }
        s.setTestDataId(dataId);
        s.setFeederStrategy(dataId == null ? null : strategy);
        s.setUpdatedAt(Instant.now());
        return toResponse(scriptRepository.save(s));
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
                s.getContent().length(),
                s.getTestDataId(), testDataName(s.getTestDataId()), strategy(s.getFeederStrategy()));
    }

    private String testDataName(String testDataId) {
        if (testDataId == null || testDataId.isBlank()) {
            return null;
        }
        return testDataRepository.findById(testDataId).map(TestData::getName).orElse(null);
    }

    private static String strategy(String s) {
        return s == null || s.isBlank() ? "CIRCULAR" : s;
    }
}
