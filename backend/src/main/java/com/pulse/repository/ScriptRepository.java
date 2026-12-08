package com.pulse.repository;

import com.pulse.domain.Script;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScriptRepository extends JpaRepository<Script, String> {
}
