package com.pulse.repository;

import com.pulse.domain.UiCase;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UiCaseRepository extends JpaRepository<UiCase, String> {

    List<UiCase> findAllByOrderByCreatedAtDesc();
}
