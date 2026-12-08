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
 * 接口定义（接口管理）：类似 Postman，保存方法、路径、请求头、Query、Body。
 * baseUrl 由执行时选择的环境提供，接口里只存相对路径。
 */
@Entity
@Table(name = "api_definitions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiDefinition {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String method;

    /** 相对路径，如 /api/users/{id} */
    @Column(nullable = false)
    private String path;

    private String description;

    /** 请求头（JSON 对象文本） */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String headers;

    /** Query 参数（JSON 对象文本） */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String queryParams;

    /** 请求体（文本） */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String body;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
