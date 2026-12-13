package com.yensf.mrtmap.controller;

import com.yensf.mrtmap.dto.Dtos.AuthRequest;
import com.yensf.mrtmap.dto.Dtos.AuthResponse;
import com.yensf.mrtmap.dto.Dtos.UserResponse;
import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.UserRepository;
import com.yensf.mrtmap.security.JwtService;
import com.yensf.mrtmap.security.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 註冊與登入。密碼以 BCrypt 雜湊儲存，登入成功回傳 JWT（效期 24 小時）。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RateLimiter rateLimiter;

    public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager, JwtService jwtService,
                          RateLimiter rateLimiter) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody AuthRequest request, HttpServletRequest httpRequest) {
        if (!rateLimiter.tryRegister(httpRequest.getRemoteAddr())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many registration attempts, try again later");
        }
        if (userRepository.existsByUsername(request.username())) {
            // 帳號是公開顯示名稱（貼文會顯示上傳者），重複時回 409 是必要 UX；
            // 不回傳其他帳號資訊，並以 rate limit 降低大量列舉帳號的速度。
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
        }
        User saved = userRepository.save(new User(request.username(), passwordEncoder.encode(request.password())));
        return new UserResponse(saved.getId(), saved.getUsername());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthRequest request, HttpServletRequest httpRequest) {
        String ip = httpRequest.getRemoteAddr();
        if (rateLimiter.isLoginLocked(ip, request.username())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed login attempts, try again later");
        }
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (BadCredentialsException e) {
            rateLimiter.recordLoginFailure(ip, request.username());
            // 帳號不存在與密碼錯誤回同一訊息，不洩漏帳號是否存在。
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        rateLimiter.clearLoginFailures(ip, request.username());
        return new AuthResponse(jwtService.generateToken(request.username()), request.username());
    }
}
