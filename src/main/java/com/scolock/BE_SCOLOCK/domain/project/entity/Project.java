package com.scolock.BE_SCOLOCK.domain.project.entity;

import com.scolock.BE_SCOLOCK.domain.guest.entity.GuestUser;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guest_owner_id", nullable = false)
    private GuestUser guestOwner;

    @Column(name = "name", nullable = false, length = 30)
    private String name;

    @Column(name = "client_name", length = 30)
    private String clientName;

    @Builder
    public Project(
            GuestUser guestOwner,
            String name,
            String clientName
    ) {
        this.guestOwner = guestOwner;
        this.name = name;
        this.clientName = clientName;
    }
}
