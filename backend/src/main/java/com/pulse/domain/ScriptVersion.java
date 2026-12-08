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
 * 脚本版本快照：每次更新脚本生成一条不可变版本记录，用于回溯与版本间对比。
 */
@Entity
@Table(name = "script_versions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScriptVersion {

    @Id
    private String id;

    @Column(name = "script_id", nullable = false)
    private String scriptId;

    @Column(nullable = false)
    private Integer version;

    @Lob
    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(name = "change_note")
    private String changeNote;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
