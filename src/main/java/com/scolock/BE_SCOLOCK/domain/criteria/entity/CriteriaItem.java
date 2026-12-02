package com.scolock.BE_SCOLOCK.domain.criteria.entity;

import com.scolock.BE_SCOLOCK.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@DynamicUpdate
@Table(name = "criteria_items", uniqueConstraints = {
        @UniqueConstraint(name = "uk_criteria_items_order", columnNames = {"criteria_version_id", "item_order"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CriteriaItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criteria_version_id", nullable = false)
    private CriteriaVersion criteriaVersion;

    @Column(name = "item_order", nullable = false)
    private Integer itemOrder;

    @Column(nullable = false, length = 30)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_ids", columnDefinition = "json")
    private String sourceIds;

    public void update(String title, String content) {
        this.title = title;
        this.content = content;
      
    public CriteriaItem(CriteriaVersion version, int order, String title, String content, String sourceIds) {
        this.criteriaVersion = version;
        this.itemOrder = order;
        this.title = title;
        this.content = content;
        this.sourceIds = sourceIds;
    }
}
