package com.pulse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 时序采样：一次执行过程中每秒的即时状态（RPS / 活跃并发 / 延迟 / 错误率），
 * 用于绘制执行过程的曲线，观察拐点与毛刺。
 */
@Entity
@Table(name = "metric_samples")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricSample {

    @Id
    private String id;

    @Column(name = "task_id", nullable = false)
    private String taskId;

    /** 采样序号（秒，从 0 开始） */
    @Column(nullable = false)
    private Integer seq;

    @Column(name = "active_users")
    private Integer activeUsers;

    private Double rps;

    @Column(name = "latency_ms")
    private Double latencyMs;

    @Column(name = "error_rate")
    private Double errorRate;
}
