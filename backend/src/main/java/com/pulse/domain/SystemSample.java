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
 * 系统指标采样：压测期间从 Prometheus 拉取的被测系统指标（CPU/GC/内存等）。
 */
@Entity
@Table(name = "system_samples")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemSample {

    @Id
    private String id;

    @Column(name = "task_id", nullable = false)
    private String taskId;

    /** 采样序号（秒，对齐压测时序） */
    @Column(nullable = false)
    private Integer seq;

    /** 指标名（如 CPU使用率 / GC暂停） */
    @Column(nullable = false)
    private String metric;

    private Double value;
}
