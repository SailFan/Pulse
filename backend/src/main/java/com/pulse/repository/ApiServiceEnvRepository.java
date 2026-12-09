package com.pulse.repository;

import com.pulse.domain.ApiServiceEnv;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiServiceEnvRepository extends JpaRepository<ApiServiceEnv, String> {

    List<ApiServiceEnv> findByServiceId(String serviceId);

    Optional<ApiServiceEnv> findByServiceIdAndEnvironmentId(String serviceId, String environmentId);

    void deleteByServiceId(String serviceId);
}
