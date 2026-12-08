package com.pulse.repository;

import com.pulse.domain.TestPlanItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestPlanItemRepository extends JpaRepository<TestPlanItem, String> {

    List<TestPlanItem> findByTestPlanIdOrderBySeqAsc(String testPlanId);

    void deleteByTestPlanId(String testPlanId);
}
