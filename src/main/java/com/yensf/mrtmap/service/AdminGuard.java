package com.yensf.mrtmap.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 管理員身分判定（階段二審核）：管理員帳號由環境變數 ADMIN_USERNAME 指定，
 * 程式碼不寫死帳號、更不寫死密碼（管理員照一般帳號註冊/登入）。
 * 未設定時沒有任何管理員，審核端點一律 403（fail closed）。
 * 正式環境在 Render 設定 ADMIN_USERNAME 為站長自己的帳號即可。
 */
@Component
public class AdminGuard {

    private final String adminUsername;

    public AdminGuard(@Value("${app.admin.username:}") String adminUsername) {
        this.adminUsername = adminUsername == null ? "" : adminUsername.trim();
    }

    public boolean isAdmin(String username) {
        return username != null && !adminUsername.isEmpty() && adminUsername.equals(username);
    }

    public void requireAdmin(String username) {
        if (!isAdmin(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin only");
        }
    }
}
