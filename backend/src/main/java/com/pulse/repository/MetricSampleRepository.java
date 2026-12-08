package com.pulse.repository;

import com.pulse.domain.MetricSample;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MetricSampleRepository extends JpaRepository<MetricSample, String> {

    List<MetricSample> findByTaskIdOrderBySeqAsc(String taskId);

    void deleteByTaskId(String taskId);
}
