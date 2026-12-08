package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Defect;
import com.pulse.dto.DefectDtos.CreateDefectRequest;
import com.pulse.dto.DefectDtos.DefectResponse;
import com.pulse.repository.DefectRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DefectService {

    private static final List<String> SEVERITIES =
            List.of("BLOCKER", "CRITICAL", "MAJOR", "MINOR", "TRIVIAL");
    private static final List<String> STATUSES =
            List.of("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED");

    private final DefectRepository defectRepository;

    public List<DefectResponse> list() {
        return defectRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public DefectResponse create(CreateDefectRequest req) {
        Instant now = Instant.now();
        Defect d = Defect.builder()
                .id(UUID.randomUUID().toString())
                .title(req.title())
                .description(req.description())
                .severity(normalizeSeverity(req.severity()))
                .status(normalizeStatus(req.status()))
                .relatedTaskId(req.relatedTaskId())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toResponse(defectRepository.save(d));
    }

    public DefectResponse update(String id, CreateDefectRequest req) {
        Defect d = defectRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("缺陷不存在: " + id));
        d.setTitle(req.title());
        d.setDescription(req.description());
        d.setSeverity(normalizeSeverity(req.severity()));
        d.setStatus(normalizeStatus(req.status()));
        d.setRelatedTaskId(req.relatedTaskId());
        d.setUpdatedAt(Instant.now());
        return toResponse(defectRepository.save(d));
    }

    public void delete(String id) {
        Defect d = defectRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("缺陷不存在: " + id));
        defectRepository.delete(d);
    }

    private static String normalizeSeverity(String s) {
        String v = s == null ? "" : s.trim().toUpperCase();
        return SEVERITIES.contains(v) ? v : "MAJOR";
    }

    private static String normalizeStatus(String s) {
        String v = s == null ? "" : s.trim().toUpperCase();
        return STATUSES.contains(v) ? v : "OPEN";
    }

    private DefectResponse toResponse(Defect d) {
        return new DefectResponse(d.getId(), d.getTitle(), d.getDescription(),
                d.getSeverity(), d.getStatus(), d.getRelatedTaskId(),
                d.getCreatedAt(), d.getUpdatedAt());
    }
}
