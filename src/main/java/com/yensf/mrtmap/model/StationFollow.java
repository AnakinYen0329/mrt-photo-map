package com.yensf.mrtmap.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * 使用者追蹤車站。與登入帳號綁定，同一使用者對同一車站 entry 只能追蹤一次
 * （user_id + station_id 唯一約束）；轉乘站同名多筆 entry 視為同一實體站，
 * 由 ProfileService 以站名去重，追蹤任一 entry 都算追蹤該站。
 */
@Entity
@Table(name = "station_follows", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "station_id"}))
public class StationFollow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false)
    private Station station;

    @Column(nullable = false)
    private Instant createdAt;

    protected StationFollow() {
    }

    public StationFollow(User user, Station station) {
        this.user = user;
        this.station = station;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Station getStation() {
        return station;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
