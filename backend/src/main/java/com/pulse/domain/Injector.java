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
 * Injector（压测执行节点）：注册多个地址，后端定时心跳检测在线状态与宿主机资源。
 */
@Entity
@Table(name = "injectors")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Injector {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(name = "base_url", nullable = false)
    private String baseUrl;

    /** 在线状态：ONLINE / OFFLINE */
    @Column(nullable = false)
    private String status;

    private Instant lastHeartbeat;

    private Double systemCpu;
    private Double processCpu;
    private Long memUsedBytes;
    private Long memTotalBytes;
    private Long netRxBps;
    private Long netTxBps;
    private Long openFiles;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
