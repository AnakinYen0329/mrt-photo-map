package com.yensf.mrtmap.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

/** JWT access token 簽發與驗證（JJWT 0.12.x），預設效期 30 分鐘，過期用 refresh token 輪替換新。
 * Secret 來自 app.jwt.secret，可用環境變數 JWT_SECRET 覆寫。 */
@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-ms:1800000}") long expirationMs) {
        byte[] decoded;
        try {
            decoded = Decoders.BASE64.decode(secret);
        } catch (RuntimeException e) {
            throw new IllegalStateException(
                    "JWT_SECRET must be a Base64 string of at least 32 bytes (generate: openssl rand -base64 48)", e);
        }
        if (decoded.length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET is too short: at least 32 bytes required (generate: openssl rand -base64 48)");
        }
        this.key = Keys.hmacShaKeyFor(decoded);
        this.expirationMs = expirationMs;
    }

    public String generateToken(String username) {
        Date now = new Date();
        return Jwts.builder()
                .subject(username)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    /** 驗證失敗（簽章不符、過期、格式錯誤）時拋出例外，由 filter 視為未登入。 */
    public String extractUsername(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claims.getSubject();
    }
}
