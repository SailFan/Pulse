package com.pulse.repository;

import com.pulse.domain.ScriptVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScriptVersionRepository extends JpaRepository<ScriptVersion, String> {

    List<ScriptVersion> findByScriptIdOrderByVersionDesc(String scriptId);

    Optional<ScriptVersion> findByScriptIdAndVersion(String scriptId, Integer version);
}
