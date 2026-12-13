package com.yensf.mrtmap.controller;

import com.yensf.mrtmap.dto.Dtos.AuthResponse;
import com.yensf.mrtmap.dto.Dtos.BindEmailRequest;
import com.yensf.mrtmap.dto.Dtos.ChangePasswordRequest;
import com.yensf.mrtmap.dto.Dtos.ForgotPasswordRequest;
import com.yensf.mrtmap.dto.Dtos.LoginRequest;
import com.yensf.mrtmap.dto.Dtos.MeResponse;
import com.yensf.mrtmap.dto.Dtos.MessageResponse;
import com.yensf.mrtmap.dto.Dtos.RefreshTokenRequest;
import com.yensf.mrtmap.dto.Dtos.RegisterRequest;
import com.yensf.mrtmap.dto.Dtos.ResetPasswordRequest;
import com.yensf.mrtmap.dto.Dtos.UserResponse;
import com.yensf.mrtmap.dto.Dtos.VerifyEmailRequest;
import com.yensf.mrtmap.dto.Dtos.VerifyEmailResponse;
import com.yensf.mrtmap.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 帳號端點（薄層，邏輯在 AuthService）。
 * 公開：register / login / refresh / logout / verify-email / forgot-password / reset-password。
 * 需登入：resend-verification / email / change-password / me（見 SecurityConfig 明確清單）。
 * Access token 30 分鐘，refresh token 7 天輪替。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        return authService.register(request, httpRequest.getRemoteAddr());
    }

    /** 登入：username 欄位可填帳號或 email。 */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return authService.login(request, httpRequest.getRemoteAddr());
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody(required = false) RefreshTokenRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody(required = false) RefreshTokenRequest request) {
        authService.logout(request);
    }

    @PostMapping("/verify-email")
    public VerifyEmailResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return authService.verifyEmail(request);
    }

    @PostMapping("/resend-verification")
    public MessageResponse resendVerification(Authentication authentication) {
        return authService.resendVerification(authentication.getName());
    }

    /** 綁定 / 更換 email（需登入）。 */
    @PostMapping("/email")
    public UserResponse bindEmail(Authentication authentication,
                                  @Valid @RequestBody BindEmailRequest request) {
        return authService.bindEmail(authentication.getName(), request);
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@RequestBody(required = false) ForgotPasswordRequest request) {
        return authService.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return authService.resetPassword(request);
    }

    @PostMapping("/change-password")
    public MessageResponse changePassword(Authentication authentication,
                                          @Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(authentication.getName(), request);
    }

    @GetMapping("/me")
    public MeResponse me(Authentication authentication) {
        return authService.me(authentication.getName());
    }
}
