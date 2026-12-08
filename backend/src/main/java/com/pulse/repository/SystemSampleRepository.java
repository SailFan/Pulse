package com.pulse.repository;

import com.pulse.domain.SystemSample;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemSampleRepository extends JpaRepository<SystemSample, String> {

    List<SystemSample> findByTaskIdOrderBySeqAsc(String taskId);

    void deleteByTaskId(String taskId);
}
