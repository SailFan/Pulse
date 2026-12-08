package com.pulse.repository;

import com.pulse.domain.Task;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, String> {

    List<Task> findAllByOrderByCreatedAtDesc();

    List<Task> findByPlanIdOrderByCreatedAtDesc(String planId);

    List<Task> findByPlanIdOrderByCreatedAtAsc(String planId);

    long countByPlanId(String planId);

    List<Task> findByTestPlanIdOrderByCreatedAtDesc(String testPlanId);
}
