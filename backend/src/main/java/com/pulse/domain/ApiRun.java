package com.pulse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 接口集合的一次运行记录。 */
@Entity
@Table(name = "api_runs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiRun {

    @Id
    private String id;

    @Column(name = "collection_id")
    private String collectionId;

    private String collectionName;

    @Column(name = "environment_id")
    private String environmentId;

    /** SUCCESS / FAILED */
    @Column(nullable = false)
    private String status;

    private Integer total;

    private Integer passed;

    private Integer failed;

    @Column(name = "duration_ms")
    private Long durationMs;

    /** 每个接口的执行明细（JSON 数组） */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String resultsJson;

    /** 本次运行结束时的变量快照（JSON 对象），用于集合工作区显示当前参数 */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String variablesJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
