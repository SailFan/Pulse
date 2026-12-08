package com.pulse.repository;

import com.pulse.domain.ApiDefinition;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiDefinitionRepository extends JpaRepository<ApiDefinition, String> {

    List<ApiDefinition> findAllByOrderByCreatedAtDesc();
}
