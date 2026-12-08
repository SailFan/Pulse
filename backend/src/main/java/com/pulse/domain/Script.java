package com.pulse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "scripts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Script {

    public enum Lang {
        SCALA, JAVA
    }

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Lang lang;

    @Lob
    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    /** 当前版本号（从 1 开始；历史脚本可能为空，视为 1） */
    @Column(name = "current_version")
    private Integer currentVersion;

    /** 脚本级绑定的测试数据（可选）：执行时写入 resources，供 __FEEDER__ 注入使用。 */
    @Column(name = "test_data_id")
    private String testDataId;

    /** 取数策略：QUEUE / CIRCULAR / RANDOM / SHUFFLE，为空按 CIRCULAR 处理。 */
    @Column(name = "feeder_strategy")
    private String feederStrategy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;
}
