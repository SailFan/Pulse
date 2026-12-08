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

@Entity
@Table(name = "tasks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Task {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(name = "script_id", nullable = false)
    private String scriptId;

    @Column(name = "environment_id", nullable = false)
    private String environmentId;

    /** 所属测试计划（可空，表示独立任务） */
    @Column(name = "plan_id")
    private String planId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status;

    /** 固定并发用户数 */
    @Column(nullable = false)
    private int concurrency;

    /** 持续时长（秒） */
    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    /** 爬坡时长（秒） */
    @Column(name = "ramp_seconds", nullable = false)
    private int rampSeconds;

    /** 失败原因归类：编译失败 / 连接失败 / 阈值未达标 / 资源不足 / 超时 / 手动取消 */
    @Column(name = "failure_reason")
    private String failureReason;

    /** 执行进度 0-100 */
    @Column(nullable = false)
    private int progress;

    /** 阈值快照：p95 上限（ms），可空表示不校验 */
    private Double targetP95;

    /** 阈值快照：错误率上限（0~1），可空表示不校验 */
    private Double targetErrorRate;

    /** 断言结果：PASS / FAIL，无断言时为 null */
    @Column(name = "assertion_result")
    private String assertionResult;

    /** 断言结论描述 */
    @Column(name = "assertion_summary", columnDefinition = "TEXT")
    private String assertionSummary;

    /** 执行所用脚本版本号 */
    @Column(name = "script_version")
    private Integer scriptVersion;

    /** 压力模型：CONCURRENT / RPS / STEPS（历史数据为空视为 CONCURRENT） */
    @Column(name = "load_model")
    private String loadModel;

    /** RPS 模型：目标每秒请求数 */
    @Column(name = "target_rps")
    private Integer targetRps;

    /** 阶梯模型：每步增加用户数 */
    @Column(name = "step_users")
    private Integer stepUsers;

    /** 阶梯模型：每步持续秒数 */
    @Column(name = "step_duration_seconds")
    private Integer stepDurationSeconds;

    /** 监控快照：Prometheus 地址（可空） */
    @Column(name = "monitor_base_url")
    private String monitorBaseUrl;

    /** 监控快照：指标查询 JSON 数组 */
    @Column(name = "monitor_queries", columnDefinition = "TEXT")
    private String monitorQueries;

    /** 测试数据快照 id */
    @Column(name = "test_data_id")
    private String testDataId;

    /** 所属测试计划（跨类型编排）id，可空 */
    @Column(name = "test_plan_id")
    private String testPlanId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant startedAt;

    private Instant finishedAt;
}
