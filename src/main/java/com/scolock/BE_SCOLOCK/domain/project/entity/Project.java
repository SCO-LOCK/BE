package com.scolock.BE_SCOLOCK.domain.project.entity;

import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "projects", indexes = {
        @Index(name = "idx_projects_owner_created", columnList = "owner_id, created_at")
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Project extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @Column(name = "name", nullable = false, length = 30)
    private String name;

    @Column(name = "client_name", length = 30)
    private String clientName;

    @Builder
    public Project(
            User owner,
            String name,
            String clientName
    ) {
        this.owner = Objects.requireNonNull(owner, "owner");
        this.name = name;
        this.clientName = clientName;
    }
}
