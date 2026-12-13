package com.yensf.mrtmap.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * 一次性帳號 token（email 驗證 / 密碼重設）。
 * 資料庫只存 SHA-256 雜湊（tokenHash），原始 token 只出現在寄給使用者的連結裡，
 * 資料庫外洩也無法反推出可用 token。usedAt 非 null 表示已使用或已被新 token 作廢。
 */
@Entity
@Table(name = "auth_tokens")
public class AuthToken {

    public enum Type {
        VERIFY_EMAIL,
        PASSWORD_RESET
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Type type;

    /** 原始 token 的 SHA-256 hex 雜湊（64 字元）。 */
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Instant expiresAt;

    /** 使用（或被新發同類型 token 作廢）時間；null 表示尚未使用。 */
    private Instant usedAt;

    @Column(nullable = false)
    private Instant createdAt;

    protected AuthToken() {
    }

    public AuthToken(User user, Type type, String tokenHash, Instant expiresAt) {
        this.user = user;
        this.type = type;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Type getType() {
        return type;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public void markUsed(Instant when) {
        this.usedAt = when;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
