package com.pulse.repository;

import com.pulse.domain.Report;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, String> {

    Optional<Report> findByTaskId(String taskId);
}
