package com.pulse.repository;

import com.pulse.domain.Plan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, String> {

    List<Plan> findAllByOrderByCreatedAtDesc();

    long countByEnvironmentId(String environmentId);
}
