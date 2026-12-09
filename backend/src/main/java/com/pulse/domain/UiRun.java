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

/** UI 用例的触发/执行记录（由 CI 回调更新最终状态）。 */
@Entity
@Table(name = "ui_runs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UiRun {

    @Id
    private String id;

    @Column(name = "case_id")
    private String caseId;

    private String caseName;

    /** PENDING / TRIGGERED / SUCCESS / FAILED */
    @Column(nullable = false)
    private String status;

    /** MANUAL / PLAN / SCHEDULED */
    @Column(name = "trigger_type")
    private String triggerType;

    @Column(columnDefinition = "TEXT")
    private String message;

    /** 执行节点与节点内 runId（RUNNER 模式） */
    @Column(name = "runner_id")
    private String runnerId;

    @Column(name = "runner_run_id")
    private String runnerRunId;

    /** 步骤结果（JSON 数组） */
    @Lob
    @Column(name = "steps_json", columnDefinition = "TEXT")
    private String stepsJson;

    /** 附件（截图/视频/trace 的引用，JSON 数组） */
    @Lob
    @Column(name = "artifacts_json", columnDefinition = "TEXT")
    private String artifactsJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
