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

/**
 * UI 测试用例：平台负责编排步骤（goto/click/input/assert/wait），
 * 真正的浏览器执行交给 CI（Playwright / Selenium），通过 Webhook 触发、回调回传结果。
 */
@Entity
@Table(name = "ui_cases")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UiCase {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    private String description;

    /** 浏览器：chrome / firefox / webkit */
    private String browser;

    /** 步骤列表（JSON 数组），每步 {action, selector, value, timeout} */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String steps;

    /** CI 触发地址（Jenkins / GitHub Actions / 自定义网关） */
    @Column(name = "ci_webhook", columnDefinition = "TEXT")
    private String ciWebhook;

    /** 触发鉴权 Token（可空，作为 Bearer 发送） */
    @Column(name = "ci_token")
    private String ciToken;

    /** 执行方式：CI（外部流水线） / RUNNER（平台内置 UI Runner） */
    @Column(name = "executor_type")
    private String executorType;

    /** 指定 UI Runner（可空表示自动选择在线节点） */
    @Column(name = "runner_id")
    private String runnerId;

    /** 用例变量（JSON 对象），步骤里可用 {{变量}} 引用 */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String variables;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
