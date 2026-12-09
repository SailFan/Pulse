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
 * 环境（PRD F11）：与脚本分离，脚本内不出现真实地址。
 */
@Entity
@Table(name = "environments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Environment {

    public enum Type {
        TEST, STAGING, PERF, PROD
    }

    @Id
    private String id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String baseUrl;

    private String description;

    /** 自定义请求头（JSON 字符串，如 {"Authorization":"Bearer xxx"}） */
    @Column(columnDefinition = "TEXT")
    private String headers;

    /** 环境变量（JSON 对象文本），可在请求中用 {{变量名}} 引用，也可由前置脚本写入 */
    @Column(columnDefinition = "TEXT")
    private String variables;

    /** 连接超时（毫秒） */
    @Column(name = "connect_timeout_ms")
    private Integer connectTimeoutMs;    /** 读超时（毫秒） */
    @Column(name = "read_timeout_ms")
    private Integer readTimeoutMs;

    /** 关联的凭证 id（可空，用于注入认证请求头） */
    @Column(name = "credential_id")
    private String credentialId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
