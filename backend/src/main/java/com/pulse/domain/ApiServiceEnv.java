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
 * 服务在某环境下的公共配置：baseUrl 与公共请求头。
 * 执行时优先级：服务环境配置 > 环境全局配置。
 */
@Entity
@Table(name = "api_service_envs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiServiceEnv {

    @Id
    private String id;

    @Column(name = "service_id", nullable = false)
    private String serviceId;

    @Column(name = "environment_id", nullable = false)
    private String environmentId;

    @Column(name = "base_url")
    private String baseUrl;

    /** 公共请求头（JSON 对象文本），接口可覆盖同名头 */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String headers;

    private Instant updatedAt;
}
