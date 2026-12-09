package com.pulse.repository;

import com.pulse.domain.UiRun;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UiRunRepository extends JpaRepository<UiRun, String> {

    List<UiRun> findTop50ByOrderByCreatedAtDesc();

    List<UiRun> findTop50ByCaseIdOrderByCreatedAtDesc(String caseId);

    List<UiRun> findByRunnerRunIdIsNotNullAndStatusIn(java.util.Collection<String> statuses);
}
