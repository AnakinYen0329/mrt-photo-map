package com.yensf.mrtmap.controller;

import com.yensf.mrtmap.dto.Dtos.AdminReportResponse;
import com.yensf.mrtmap.dto.Dtos.PostResponse;
import com.yensf.mrtmap.service.AdminGuard;
import com.yensf.mrtmap.service.PostService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理員審核（階段二）：檢舉清單、下架、恢復。
 * 管理員帳號由環境變數 ADMIN_USERNAME 指定（見 AdminGuard），
 * 未登入 401、登入但非管理員 403；未設定 ADMIN_USERNAME 時無人可審核。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final PostService postService;
    private final AdminGuard adminGuard;

    public AdminController(PostService postService, AdminGuard adminGuard) {
        this.postService = postService;
        this.adminGuard = adminGuard;
    }

    /** 全部檢舉，最新在前。 */
    @GetMapping("/reports")
    public List<AdminReportResponse> reports(Authentication authentication) {
        adminGuard.requireAdmin(authentication.getName());
        return postService.adminReports();
    }

    /** 下架貼文（隱藏，待審檢舉標記已處理）。 */
    @PostMapping("/posts/{id}/hide")
    public PostResponse hide(Authentication authentication, @PathVariable long id) {
        adminGuard.requireAdmin(authentication.getName());
        return postService.adminHidePost(id);
    }

    /** 恢復貼文（取消隱藏，待審檢舉標記駁回）。 */
    @PostMapping("/posts/{id}/restore")
    public PostResponse restore(Authentication authentication, @PathVariable long id) {
        adminGuard.requireAdmin(authentication.getName());
        return postService.adminRestorePost(id);
    }
}
