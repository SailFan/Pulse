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
 * 服务 / 应用：接口的一级归类，也是公共配置的载体
 * （各环境 baseUrl、公共请求头都挂在这里，接口不再重复）。
 */
@Entity
@Table(name = "api_services")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiService {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    /** 服务编码，如 order-service */
    @Column(name = "service_code")
    private String code;

    private String description;

    private String owner;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
