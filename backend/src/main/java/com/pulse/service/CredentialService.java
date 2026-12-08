package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Credential;
import com.pulse.dto.CredentialDtos.CreateCredentialRequest;
import com.pulse.dto.CredentialDtos.CredentialResponse;
import com.pulse.repository.CredentialRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CredentialService {

    private final CredentialRepository credentialRepository;

    public List<CredentialResponse> list() {
        return credentialRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public CredentialResponse create(CreateCredentialRequest req) {
        Instant now = Instant.now();
        Credential c = Credential.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .credentialType(normalizeType(req.credentialType()))
                .username(req.username())
                .secret(req.secret())
                .description(req.description())
                .endpoint(req.endpoint())
                .model(req.model())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toResponse(credentialRepository.save(c));
    }

    public CredentialResponse update(String id, CreateCredentialRequest req) {
        Credential c = findById(id);
        c.setName(req.name());
        c.setCredentialType(normalizeType(req.credentialType()));
        c.setUsername(req.username());
        // secret 为空表示不修改
        if (req.secret() != null && !req.secret().isBlank()) {
            c.setSecret(req.secret());
        }
        c.setDescription(req.description());
        c.setEndpoint(req.endpoint());
        c.setModel(req.model());
        c.setUpdatedAt(Instant.now());
        return toResponse(credentialRepository.save(c));
    }

    public void delete(String id) {
        credentialRepository.delete(findById(id));
    }

    private Credential findById(String id) {
        return credentialRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("凭证不存在: " + id));
    }

    private static String normalizeType(String t) {
        String v = t == null ? "" : t.trim().toUpperCase();
        return List.of("BASIC", "TOKEN", "APIKEY", "CERT").contains(v) ? v : "TOKEN";
    }

    private CredentialResponse toResponse(Credential c) {
        boolean hasSecret = c.getSecret() != null && !c.getSecret().isBlank();
        return new CredentialResponse(c.getId(), c.getName(), c.getCredentialType(),
                c.getUsername(), hasSecret, c.getDescription(),
                c.getEndpoint(), c.getModel(), c.getCreatedAt(), c.getUpdatedAt());
    }
}
