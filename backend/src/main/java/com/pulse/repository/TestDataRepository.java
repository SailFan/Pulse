package com.pulse.repository;

import com.pulse.domain.TestData;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestDataRepository extends JpaRepository<TestData, String> {

    List<TestData> findAllByOrderByCreatedAtDesc();
}
