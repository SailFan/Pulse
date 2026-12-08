package com.pulse.web;

import com.pulse.dto.CredentialDtos.CreateCredentialRequest;
import com.pulse.dto.CredentialDtos.CredentialResponse;
import com.pulse.service.CredentialService;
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
@RequestMapping("/api/credentials")
@RequiredArgsConstructor
public class CredentialController {

    private final CredentialService credentialService;

    @GetMapping
    public List<CredentialResponse> list() {
        return credentialService.list();
    }

    @PostMapping
    public CredentialResponse create(@Valid @RequestBody CreateCredentialRequest req) {
        return credentialService.create(req);
    }

    @PutMapping("/{id}")
    public CredentialResponse update(@PathVariable String id, @Valid @RequestBody CreateCredentialRequest req) {
        return credentialService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        credentialService.delete(id);
    }
}
