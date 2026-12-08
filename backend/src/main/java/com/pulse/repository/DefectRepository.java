package com.pulse.repository;

import com.pulse.domain.Defect;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DefectRepository extends JpaRepository<Defect, String> {

    List<Defect> findAllByOrderByCreatedAtDesc();
}
