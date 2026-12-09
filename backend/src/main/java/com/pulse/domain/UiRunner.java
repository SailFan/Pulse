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
 * UI 执行节点：独立部署的 Playwright Runner，平台定时心跳检测在线状态与资源。
 * 与 Injector 同样的管理模式（注册地址、心跳、资源、执行时选择）。
 */
@Entity
@Table(name = "ui_runners")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UiRunner {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(name = "base_url", nullable = false)
    private String baseUrl;

    /** ONLINE / OFFLINE */
    @Column(nullable = false)
    private String status;

    private Instant lastHeartbeat;

    /** runner 支持的浏览器 / 版本 */
    private String browser;
    private String version;

    private Double systemCpu;
    private Long memUsedBytes;
    private Long memTotalBytes;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
