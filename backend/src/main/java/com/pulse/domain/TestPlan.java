package com.pulse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 测试计划（跨类型编排）：关联多个测试项（性能场景 / 接口用例 / UI 用例），统一执行。
 */
@Entity
@Table(name = "test_plans")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TestPlan {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** 接口 / UI 计划执行时使用的环境（性能场景各自用计划内场景的环境）。 */
    @Column(name = "environment_id")
    private String environmentId;

    /** 是否启用定时任务（仅接口 / UI 类型计划可用）。 */
    @Column(name = "schedule_enabled")
    private Boolean scheduleEnabled;

    /** 定时表达式（Spring 5 段 Cron，如 0 2 * * *）。 */
    @Column(name = "schedule_cron")
    private String scheduleCron;

    /** 上次由定时器触发的时间，用于去重。 */
    @Column(name = "last_triggered_at")
    private Instant lastTriggeredAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
