package com.pulse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 测试计划的关联项：type 为 PERF / API / UI，refId 指向对应模块的 id。
 */
@Entity
@Table(name = "test_plan_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TestPlanItem {

    @Id
    private String id;

    @Column(name = "test_plan_id", nullable = false)
    private String testPlanId;

    /** 类型：PERF（性能场景）/ API（接口用例）/ UI（UI 用例） */
    @Column(name = "item_type", nullable = false)
    private String itemType;

    @Column(name = "ref_id", nullable = false)
    private String refId;

    @Column(nullable = false)
    private Integer seq;
}
