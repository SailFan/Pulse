package com.pulse.repository;

import com.pulse.domain.TestPlan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestPlanRepository extends JpaRepository<TestPlan, String> {

    List<TestPlan> findAllByOrderByCreatedAtDesc();
}
