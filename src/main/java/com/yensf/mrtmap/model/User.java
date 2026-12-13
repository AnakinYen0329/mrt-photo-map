package com.yensf.mrtmap.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/**
 * 註冊使用者。密碼只存 BCrypt 雜湊，不存明文。表名避開 H2 保留字 USER。
 *
 * <p>階段一帳號專業化新增 email / emailVerified / createdAt，皆為 additive schema：
 * email 可為 null（舊帳號尚未綁定）；emailVerified 欄位 default true，
 * ddl-auto=update 新增欄位時舊列自動視為已驗證，不會把舊帳號鎖死；
 * createdAt 有資料庫 default，舊列補上遷移當下時間，新列由程式寫入實際註冊時間。
 */
@Entity
@Table(name = "app_users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, unique = true)
    private String username;

    /** BCrypt 雜湊後的密碼。 */
    @NotBlank
    @Column(nullable = false)
    private String passwordHash;

    /** 正規化後（trim + lowercase）的 email；舊帳號未綁定時為 null。 */
    @Column(unique = true, length = 254)
    private String email;

    /**
     * email 是否已驗證。default true 是為了舊帳號遷移：新增欄位時既有列自動已驗證。
     * 新註冊帳號在寄信強制模式下由 AuthService 明確設為 false，驗證完成才改 true。
     */
    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean emailVerified = true;

    @Column(nullable = false, columnDefinition = "timestamp with time zone default CURRENT_TIMESTAMP")
    private Instant createdAt;

    protected User() {
    }

    /** 舊帳號建構子（無 email、視為已驗證），保留給既有呼叫端與舊資料情境。 */
    public User(String username, String passwordHash) {
        this(username, null, passwordHash, true);
    }

    public User(String username, String email, String passwordHash, boolean emailVerified) {
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.emailVerified = emailVerified;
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

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
