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
 * 报告：结构化指标入库 + 原生 HTML 落盘（报告目录 pulse.report.dir）。
 */
@Entity
@Table(name = "reports")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Report {

    @Id
    private String id;

    @Column(name = "task_id", nullable = false, unique = true)
    private String taskId;

    private Double minResponseTime;
    private Double meanResponseTime;
    private Double p50;
    private Double p90;
    private Double p95;
    private Double p99;
    private Double maxResponseTime;

    private Long totalRequests;
    private Long successCount;
    private Long errorCount;
    private Double errorRate;
    private Double rps;

    /** 结论摘要文本 */
    @Column(columnDefinition = "TEXT")
    private String summaryText;

    /** 失败请求明细（JSON 数组） */
    @Column(columnDefinition = "TEXT")
    private String errors;

    /** 错误随时间时序（JSON 数组） */
    @Column(name = "error_time_series", columnDefinition = "TEXT")
    private String errorTimeSeries;

    /** 原生报告 HTML 落盘路径 */
    private String reportPath;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
