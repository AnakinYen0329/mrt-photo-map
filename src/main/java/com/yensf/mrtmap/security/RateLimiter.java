package com.yensf.mrtmap.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 簡單的單機滑動視窗 rate limiter：保護註冊（防大量建帳號）、登入（防密碼猜測）、
 * 上傳（防灌爆儲存空間）與帳號信件（重寄驗證信 / 忘記密碼，防信箱轟炸）。
 * 計數只存在記憶體，多實例部署時需改用 Redis 或閘道層限制，見 README 部署前清單。
 */
@Component
public class RateLimiter {

    /** 重寄驗證信（與綁定 email 寄信共用）：每帳號每小時上限。 */
    static final int RESEND_VERIFICATION_PER_HOUR = 3;

    /** 忘記密碼寄信：每 email 每小時上限（超過靜默不寄，回應不變）。 */
    static final int FORGOT_PASSWORD_PER_HOUR = 3;

    private final int registerPerHour;
    private final int loginFailuresPer15Min;
    private final int uploadPerHour;
    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

    public RateLimiter(@Value("${app.rate-limit.register-per-hour:30}") int registerPerHour,
                       @Value("${app.rate-limit.login-failures-per-15min:10}") int loginFailuresPer15Min,
                       @Value("${app.rate-limit.upload-per-hour:60}") int uploadPerHour) {
        this.registerPerHour = registerPerHour;
        this.loginFailuresPer15Min = loginFailuresPer15Min;
        this.uploadPerHour = uploadPerHour;
    }

    /** 註冊：同一 IP 每小時上限。回 true 表示允許（並記錄這次）。 */
    public boolean tryRegister(String ip) {
        return tryAcquire("register:" + ip, registerPerHour, Duration.ofHours(1));
    }

    /** 登入失敗前先檢查是否已被鎖定（同一 IP＋帳號 15 分鐘內失敗次數達上限）。 */
    public boolean isLoginLocked(String ip, String username) {
        return count("login-fail:" + ip + ":" + username, Duration.ofMinutes(15)) >= loginFailuresPer15Min;
    }

    public void recordLoginFailure(String ip, String username) {
        record("login-fail:" + ip + ":" + username, Duration.ofMinutes(15));
    }

    public void clearLoginFailures(String ip, String username) {
        hits.remove("login-fail:" + ip + ":" + username);
    }

    /** 上傳：同一帳號每小時上限。 */
    public boolean tryUpload(String username) {
        return tryAcquire("upload:" + username, uploadPerHour, Duration.ofHours(1));
    }

    /** 重寄驗證信：同一帳號每小時上限 3 次。回 true 表示允許（並記錄這次）。 */
    public boolean tryResendVerification(String username) {
        return tryAcquire("resend-verification:" + username,
                RESEND_VERIFICATION_PER_HOUR, Duration.ofHours(1));
    }

    /** 忘記密碼：同一 email（正規化後）每小時上限 3 次。回 true 表示允許寄信（並記錄這次）。 */
    public boolean tryForgotPassword(String email) {
        return tryAcquire("forgot-password:" + email,
                FORGOT_PASSWORD_PER_HOUR, Duration.ofHours(1));
    }

    private boolean tryAcquire(String key, int limit, Duration window) {
        if (count(key, window) >= limit) {
            return false;
        }
        record(key, window);
        return true;
    }

    private int count(String key, Duration window) {
        Deque<Instant> deque = hits.get(key);
        if (deque == null) {
            return 0;
        }
        synchronized (deque) {
            prune(deque, window);
            return deque.size();
        }
    }

    private void record(String key, Duration window) {
        Deque<Instant> deque = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            prune(deque, window);
            deque.addLast(Instant.now());
        }
    }

    private static void prune(Deque<Instant> deque, Duration window) {
        Instant cutoff = Instant.now().minus(window);
        while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
            deque.pollFirst();
        }
    }
}
