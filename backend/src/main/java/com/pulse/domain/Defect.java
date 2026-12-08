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
 * 缺陷（bug）：跨测试类型统一管理，可关联某次执行任务。
 */
@Entity
@Table(name = "defects")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Defect {

    @Id
    private String id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** 严重程度：BLOCKER / CRITICAL / MAJOR / MINOR / TRIVIAL */
    @Column(nullable = false)
    private String severity;

    /** 状态：OPEN / IN_PROGRESS / RESOLVED / CLOSED */
    @Column(nullable = false)
    private String status;

    /** 关联任务 id（可选） */
    @Column(name = "related_task_id")
    private String relatedTaskId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
