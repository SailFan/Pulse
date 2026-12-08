package com.pulse.repository;

import com.pulse.domain.Credential;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CredentialRepository extends JpaRepository<Credential, String> {

    List<Credential> findAllByOrderByCreatedAtDesc();
}
