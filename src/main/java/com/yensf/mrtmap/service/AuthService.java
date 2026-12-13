package com.yensf.mrtmap.service;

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
import com.yensf.mrtmap.model.AuthToken;
import com.yensf.mrtmap.model.RefreshToken;
import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.AuthTokenRepository;
import com.yensf.mrtmap.repository.RefreshTokenRepository;
import com.yensf.mrtmap.repository.UserRepository;
import com.yensf.mrtmap.security.JwtService;
import com.yensf.mrtmap.security.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * 帳號邏輯（階段一帳號專業化）：註冊、登入（帳號或 email）、refresh token 輪替、
 * email 驗證、忘記/重設密碼、改密碼、綁定 email。
 *
 * <p>Token 原則：原始 token 為 SecureRandom 32 bytes Base64url，資料庫只存 SHA-256 雜湊；
 * 驗證 token 24 小時、重設 token 1 小時、皆一次性，新發同類型作廢舊的；
 * refresh token 7 天、每次使用輪替，已撤銷 token 再被使用視為竊取，撤銷該用戶全部 refresh。
 *
 * <p>寄信未設定模式（MailService.isVerificationEnforced() = false）下註冊 email 可選、
 * 帳號自動已驗證，確保 CI 與正式尚未填 Brevo key 的過渡期不被鎖死。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    static final Duration VERIFY_TOKEN_TTL = Duration.ofHours(24);
    static final Duration RESET_TOKEN_TTL = Duration.ofHours(1);
    static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    private static final String FORGOT_PASSWORD_MESSAGE =
            "If an account with that email exists, a password reset link has been sent.";

    private final UserRepository userRepository;
    private final AuthTokenRepository authTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RateLimiter rateLimiter;
    private final MailService mailService;
    private final AdminGuard adminGuard;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       AuthTokenRepository authTokenRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       RateLimiter rateLimiter,
                       MailService mailService,
                       AdminGuard adminGuard) {
        this.userRepository = userRepository;
        this.authTokenRepository = authTokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.mailService = mailService;
        this.adminGuard = adminGuard;
    }

    @Transactional
    public UserResponse register(RegisterRequest request, String ip) {
        if (!rateLimiter.tryRegister(ip)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many registration attempts, try again later");
        }
        if (userRepository.existsByUsername(request.username())) {
            // 帳號是公開顯示名稱（貼文會顯示上傳者），重複時回 409 是必要 UX；
            // 不回傳其他帳號資訊，並以 rate limit 降低大量列舉帳號的速度。
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
        }
        String email = normalizeEmail(request.email());
        boolean enforced = mailService.isVerificationEnforced();
        if (enforced && email == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        if (email != null && userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already taken");
        }
        // 非強制模式自動已驗證；強制模式未驗證，寄驗證信（寄信失敗不擋註冊，可重寄）。
        User saved = userRepository.save(new User(request.username(), email,
                passwordEncoder.encode(request.password()), !enforced));
        if (enforced) {
            String rawToken = issueAuthToken(saved, AuthToken.Type.VERIFY_EMAIL, VERIFY_TOKEN_TTL);
            sendVerificationQuietly(saved, rawToken);
        }
        return userResponse(saved);
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ip) {
        String identifier = request.username().trim();
        if (rateLimiter.isLoginLocked(ip, identifier)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed login attempts, try again later");
        }
        // username 欄位可填帳號或 email：先找帳號（帳號剛好長得像 email 時以帳號為準），
        // 再以正規化 email 找。JWT subject 一律用正式 username。
        Optional<User> found = userRepository.findByUsername(identifier);
        if (found.isEmpty()) {
            String email = normalizeEmail(identifier);
            if (email != null) {
                found = userRepository.findByEmail(email);
            }
        }
        String canonicalUsername = found.map(User::getUsername).orElse(identifier);
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(canonicalUsername, request.password()));
        } catch (BadCredentialsException e) {
            rateLimiter.recordLoginFailure(ip, identifier);
            // 帳號不存在與密碼錯誤回同一訊息，不洩漏帳號是否存在。
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        rateLimiter.clearLoginFailures(ip, identifier);
        User user = found.orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        return authResponse(user);
    }

    /**
     * Refresh 輪替：舊 token 撤銷、發新 access + refresh。
     * 已撤銷 token 再被使用視為竊取，撤銷該用戶全部 refresh token 後回 401；
     * 因此 noRollbackFor 讓撤銷在拋出 401 時仍 commit。
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse refresh(RefreshTokenRequest request) {
        String rawToken = request == null ? null : request.refreshToken();
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        RefreshToken token = refreshTokenRepository.findByTokenHash(sha256Hex(rawToken.trim()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        Instant now = Instant.now();
        if (token.getRevokedAt() != null) {
            User user = token.getUser();
            // 先取 username 初始化 proxy，bulk update clearAutomatically 後 proxy 不能再 lazy load。
            String username = user.getUsername();
            refreshTokenRepository.revokeAllByUser(user, now);
            log.warn("Revoked refresh token reuse detected for user {}, all refresh tokens revoked", username);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        if (!token.getExpiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        User user = token.getUser();
        token.revoke(now);
        refreshTokenRepository.save(token);
        return authResponse(user);
    }

    /** 登出：撤銷傳入的 refresh token，冪等（token 不存在或已撤銷也回 204）。 */
    @Transactional
    public void logout(RefreshTokenRequest request) {
        String rawToken = request == null ? null : request.refreshToken();
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(sha256Hex(rawToken.trim())).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.revoke(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional
    public VerifyEmailResponse verifyEmail(VerifyEmailRequest request) {
        AuthToken token = findValidAuthToken(request.token(), AuthToken.Type.VERIFY_EMAIL,
                "Invalid or expired verification token");
        User user = token.getUser();
        token.markUsed(Instant.now());
        user.setEmailVerified(true);
        authTokenRepository.save(token);
        userRepository.save(user);
        return new VerifyEmailResponse(user.getUsername(), true);
    }

    /** 重寄驗證信（需登入）：每帳號每小時 3 次；已驗證回訊息說明；舊帳號無 email 回 400。 */
    @Transactional
    public MessageResponse resendVerification(String username) {
        User user = requireUser(username);
        if (user.getEmail() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No email bound to this account. Bind an email first.");
        }
        if (user.isEmailVerified()) {
            return new MessageResponse("Email already verified");
        }
        if (!mailService.isVerificationEnforced()) {
            // 寄信未設定模式無法寄信，比照註冊自動驗證，避免帳號卡在未驗證。
            user.setEmailVerified(true);
            userRepository.save(user);
            return new MessageResponse("Email verified");
        }
        if (!rateLimiter.tryResendVerification(username)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification emails, try again later");
        }
        String rawToken = issueAuthToken(user, AuthToken.Type.VERIFY_EMAIL, VERIFY_TOKEN_TTL);
        sendVerificationQuietly(user, rawToken);
        return new MessageResponse("Verification email sent");
    }

    /** 綁定 / 更換 email（需登入）：設未驗證並寄驗證信；寄信未設定模式自動驗證。 */
    @Transactional
    public UserResponse bindEmail(String username, BindEmailRequest request) {
        User user = requireUser(username);
        String email = normalizeEmail(request.email());
        Optional<User> owner = userRepository.findByEmail(email);
        if (owner.isPresent() && !owner.get().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already taken");
        }
        boolean enforced = mailService.isVerificationEnforced();
        if (email.equals(user.getEmail()) && user.isEmailVerified()) {
            return userResponse(user);
        }
        // 綁定會寄信到新地址，與重寄共用每小時 3 次限流，避免拿來轟炸他人信箱。
        if (enforced && !rateLimiter.tryResendVerification(username)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification emails, try again later");
        }
        user.setEmail(email);
        user.setEmailVerified(!enforced);
        userRepository.save(user);
        // 換 email 後，寄到舊地址的密碼重設連結一併作廢。
        authTokenRepository.invalidateUnused(user, AuthToken.Type.PASSWORD_RESET, Instant.now());
        if (enforced) {
            String rawToken = issueAuthToken(user, AuthToken.Type.VERIFY_EMAIL, VERIFY_TOKEN_TTL);
            sendVerificationQuietly(user, rawToken);
        }
        return userResponse(user);
    }

    /**
     * 忘記密碼：永遠回 generic 訊息防帳號列舉。帳號存在且未超過限流（每 email 每小時 3 次）
     * 才寄重設信；超過限流靜默不寄，回應不變。
     */
    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest request) {
        String email = request == null ? null : normalizeEmail(request.email());
        if (email != null && rateLimiter.tryForgotPassword(email)) {
            userRepository.findByEmail(email).ifPresent(user -> {
                String rawToken = issueAuthToken(user, AuthToken.Type.PASSWORD_RESET, RESET_TOKEN_TTL);
                sendPasswordResetQuietly(user, rawToken);
            });
        }
        return new MessageResponse(FORGOT_PASSWORD_MESSAGE);
    }

    /** 重設密碼：成功後撤銷全部 refresh token，所有裝置需重新登入。 */
    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        AuthToken token = findValidAuthToken(request.token(), AuthToken.Type.PASSWORD_RESET,
                "Invalid or expired password reset token");
        User user = token.getUser();
        Instant now = Instant.now();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        if (user.getEmail() != null) {
            // 能點重設連結代表持有該 email，一併視為已驗證。
            user.setEmailVerified(true);
        }
        token.markUsed(now);
        userRepository.save(user);
        authTokenRepository.save(token);
        refreshTokenRepository.revokeAllByUser(user, now);
        authTokenRepository.invalidateUnused(user, AuthToken.Type.PASSWORD_RESET, now);
        return new MessageResponse("Password has been reset. Please log in again.");
    }

    /** 改密碼（需登入）：舊密碼錯回 401；成功撤銷其他 refresh token，保留傳入的那個。 */
    @Transactional
    public MessageResponse changePassword(String username, ChangePasswordRequest request) {
        User user = requireUser(username);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        Instant now = Instant.now();
        String keepToken = request.refreshToken();
        if (keepToken != null && !keepToken.isBlank()) {
            refreshTokenRepository.revokeAllByUserExcept(user, sha256Hex(keepToken.trim()), now);
        } else {
            refreshTokenRepository.revokeAllByUser(user, now);
        }
        // 改密碼後，之前寄出的密碼重設連結一併作廢。
        authTokenRepository.invalidateUnused(user, AuthToken.Type.PASSWORD_RESET, now);
        return new MessageResponse("Password changed");
    }

    @Transactional(readOnly = true)
    public MeResponse me(String username) {
        User user = requireUser(username);
        return new MeResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.isEmailVerified(), user.getCreatedAt(), adminGuard.isAdmin(user.getUsername()));
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
    }

    private AuthToken findValidAuthToken(String rawToken, AuthToken.Type type, String errorMessage) {
        AuthToken token = authTokenRepository.findByTokenHashAndType(sha256Hex(rawToken.trim()), type)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage));
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
        }
        return token;
    }

    /** 發一次性 token：先作廢同類型未用 token，資料庫只存雜湊，回傳原始 token 供寄信。 */
    private String issueAuthToken(User user, AuthToken.Type type, Duration ttl) {
        authTokenRepository.invalidateUnused(user, type, Instant.now());
        String rawToken = randomToken();
        authTokenRepository.save(new AuthToken(user, type, sha256Hex(rawToken), Instant.now().plus(ttl)));
        return rawToken;
    }

    private String issueRefreshToken(User user) {
        String rawToken = randomToken();
        refreshTokenRepository.save(new RefreshToken(user, sha256Hex(rawToken),
                Instant.now().plus(REFRESH_TOKEN_TTL)));
        return rawToken;
    }

    private AuthResponse authResponse(User user) {
        return new AuthResponse(jwtService.generateToken(user.getUsername()), issueRefreshToken(user),
                user.getUsername(), user.getEmail(), user.isEmailVerified());
    }

    private static UserResponse userResponse(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.isEmailVerified());
    }

    /** 寄信失敗不擋主流程（BrevoMailService 已吞錯誤，這裡再兜一層）。 */
    private void sendVerificationQuietly(User user, String rawToken) {
        try {
            mailService.sendVerificationEmail(user, rawToken);
        } catch (RuntimeException e) {
            log.error("Failed to send verification email for user {}", user.getUsername(), e);
        }
    }

    private void sendPasswordResetQuietly(User user, String rawToken) {
        try {
            mailService.sendPasswordResetEmail(user, rawToken);
        } catch (RuntimeException e) {
            log.error("Failed to send password reset email for user {}", user.getUsername(), e);
        }
    }

    /** email 正規化：trim + lowercase；null / 空白視同未填。 */
    static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
