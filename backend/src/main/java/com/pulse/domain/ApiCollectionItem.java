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

/** 集合项：引用一个接口定义，按 seq 顺序执行。 */
@Entity
@Table(name = "api_collection_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiCollectionItem {

    @Id
    private String id;

    @Column(name = "collection_id", nullable = false)
    private String collectionId;

    @Column(name = "api_id", nullable = false)
    private String apiId;

    @Column(nullable = false)
    private Integer seq;
}
