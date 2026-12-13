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
 * 貼文檢舉（階段二內容審核）。同一使用者對同一貼文只能檢舉一次
 * （post_id + reporter_id 唯一約束）；不同使用者檢舉達門檻時貼文自動隱藏待審。
 * status：PENDING 待審、DISMISSED 管理員駁回、ACTIONED 管理員已下架處理。
 */
@Entity
@Table(name = "post_reports",
        uniqueConstraints = @UniqueConstraint(columnNames = {"post_id", "reporter_id"}))
public class PostReport {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_DISMISSED = "DISMISSED";
    public static final String STATUS_ACTIONED = "ACTIONED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    /** 檢舉理由代碼：SPAM / INAPPROPRIATE / COPYRIGHT / OTHER。 */
    @Column(nullable = false, length = 32)
    private String reason;

    @Column(length = 500)
    private String details;

    @Column(nullable = false, length = 16)
    private String status = STATUS_PENDING;

    @Column(nullable = false)
    private Instant createdAt;

    protected PostReport() {
    }

    public PostReport(Post post, User reporter, String reason, String details) {
        this.post = post;
        this.reporter = reporter;
        this.reason = reason;
        this.details = details;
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

    public Post getPost() {
        return post;
    }

    public User getReporter() {
        return reporter;
    }

    public String getReason() {
        return reason;
    }

    public String getDetails() {
        return details;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
