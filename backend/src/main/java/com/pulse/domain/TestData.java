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
 * 测试数据：压测/接口测试使用的数据集（CSV / JSON / 文本）。
 */
@Entity
@Table(name = "test_data")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TestData {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    private String description;

    /** 数据类型：CSV / JSON / TEXT */
    @Column(name = "data_type", nullable = false)
    private String dataType;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
