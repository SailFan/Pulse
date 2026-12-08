package com.pulse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 测试计划：固定绑定「脚本 + 环境」的一次压测目标。
 * 一次计划下可发起多次执行（{@link Task}），每次执行产出一份报告，用于趋势对比。
 */
@Entity
@Table(name = "plans")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Plan {

    public enum Status {
        ACTIVE, ARCHIVED
    }

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "script_id", nullable = false)
    private String scriptId;

    @Column(name = "environment_id", nullable = false)
    private String environmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    /** p95 响应时间上限（ms），可空表示不校验 */
    private Double targetP95;

    /** 错误率上限（0~1），可空表示不校验 */
    private Double targetErrorRate;

    /** Prometheus 监控地址（可空，不启用系统监控） */
    @Column(name = "monitor_base_url")
    private String monitorBaseUrl;

    /** 监控指标查询（JSON 数组：[{"name":"CPU","expr":"..."}]） */
    @Column(name = "monitor_queries", columnDefinition = "TEXT")
    private String monitorQueries;

    /** 关联的测试数据 id（可空，用于 Gatling feeder 参数化） */
    @Column(name = "test_data_id")
    private String testDataId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
