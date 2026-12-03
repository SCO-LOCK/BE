package com.scolock.BE_SCOLOCK.domain.guest.entity;

import com.scolock.BE_SCOLOCK.global.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(name = "guest_users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GuestUser extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public static GuestUser create() {
        return new GuestUser();
    }
}
