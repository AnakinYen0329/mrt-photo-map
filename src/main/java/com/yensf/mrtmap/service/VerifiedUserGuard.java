package com.yensf.mrtmap.service;

import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 未驗證 email 的限制：上傳、按讚、評分、追蹤車站前檢查，未驗證回 403。
 * 舊帳號（email 為 null）一律放行，不因帳號專業化被鎖死；
 * 寄信未設定模式註冊的帳號自動已驗證，也不會被擋。
 */
@Component
public class VerifiedUserGuard {

    private final UserRepository userRepository;

    public VerifiedUserGuard(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void requireVerified(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
        if (user.getEmail() != null && !user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Email not verified. Please verify your email before using this feature.");
        }
    }
}
