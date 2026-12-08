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
 * 凭证：接口测试/压测使用的账号密码、Token、API Key、证书等。
 */
@Entity
@Table(name = "credentials")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Credential {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    /** 类型：BASIC / TOKEN / APIKEY / CERT */
    @Column(name = "credential_type", nullable = false)
    private String credentialType;

    private String username;

    /** 敏感信息，对外返回时脱敏（不返回明文） */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String secret;

    private String description;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
