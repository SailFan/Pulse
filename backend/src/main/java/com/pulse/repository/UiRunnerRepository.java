package com.pulse.repository;

import com.pulse.domain.UiRunner;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UiRunnerRepository extends JpaRepository<UiRunner, String> {

    List<UiRunner> findAllByOrderByCreatedAtDesc();
}
