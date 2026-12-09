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

/** 服务下的目录（两级分类的第二级），默认按接口路径首段自动生成。 */
@Entity
@Table(name = "api_directories")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiDirectory {

    @Id
    private String id;

    @Column(name = "service_id", nullable = false)
    private String serviceId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Integer sort;
}
