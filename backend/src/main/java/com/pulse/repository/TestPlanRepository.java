package com.pulse.repository;

import com.pulse.domain.TestPlan;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TestPlanRepository extends JpaRepository<TestPlan, String> {

    List<TestPlan> findAllByOrderByCreatedAtDesc();

    /** 多实例防重：只有从未触发过时才抢占。 */
    @Modifying
    @Transactional
    @Query("update TestPlan p set p.lastTriggeredAt = :now where p.id = :id and p.lastTriggeredAt is null")
    int claimIfNeverTriggered(@Param("id") String id, @Param("now") Instant now);

    /** 多实例防重：上次触发时间未被其他实例改动时才抢占。 */
    @Modifying
    @Transactional
    @Query("update TestPlan p set p.lastTriggeredAt = :now where p.id = :id and p.lastTriggeredAt = :expected")
    int claimIfUnchanged(@Param("id") String id, @Param("now") Instant now,
                         @Param("expected") Instant expected);
}
