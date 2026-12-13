package com.yensf.mrtmap.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用 Brevo transactional email API 寄帳號信（POST https://api.brevo.com/v3/smtp/email）。
 *
 * <p>模式判定：
 * <ul>
 *   <li>BREVO_API_KEY 與 MAIL_FROM 都設定：驗證強制，寄真信，連結為
 *       FRONTEND_BASE_URL/?verifyToken=... 或 ?resetToken=...</li>
 *   <li>未設定 Brevo 但 MAIL_LOG_LINKS=true：驗證強制，連結（含 token）只印 log，
 *       供本機開發點連結測試；正式環境不要開。</li>
 *   <li>都未設定：驗證不強制（註冊 email 可選、自動已驗證），寄信呼叫只寫 warn，
 *       絕不把 token 寫進 log。CI docker job 與既有測試走這個模式。</li>
 * </ul>
 * 寄信失敗（網路、Brevo 回非 2xx）只寫 error log 不拋例外，不擋註冊主流程。
 */
@Service
public class BrevoMailService implements MailService {

    private static final Logger log = LoggerFactory.getLogger(BrevoMailService.class);

    private static final String BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";
    private static final String SENDER_NAME = "捷運拍照地圖";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final String brevoApiKey;
    private final String mailFrom;
    private final boolean logLinks;
    private final String frontendBaseUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public BrevoMailService(@Value("${app.mail.brevo-api-key:}") String brevoApiKey,
                            @Value("${app.mail.from:}") String mailFrom,
                            @Value("${app.mail.log-links:false}") boolean logLinks,
                            @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl,
                            ObjectMapper objectMapper) {
        this.brevoApiKey = brevoApiKey == null ? "" : brevoApiKey.trim();
        this.mailFrom = mailFrom == null ? "" : mailFrom.trim();
        this.logLinks = logLinks;
        this.frontendBaseUrl = stripTrailingSlash(
                frontendBaseUrl == null || frontendBaseUrl.isBlank()
                        ? "http://localhost:5173" : frontendBaseUrl.trim());
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        if (!isVerificationEnforced()) {
            log.warn("Mail is not configured (BREVO_API_KEY / MAIL_FROM unset and MAIL_LOG_LINKS=false): "
                    + "email verification is NOT enforced, new accounts are auto-verified. "
                    + "Set BREVO_API_KEY and MAIL_FROM to enable verification emails.");
        } else if (!isBrevoConfigured()) {
            log.warn("MAIL_LOG_LINKS=true: verification/reset links (with tokens) will be printed to the log. "
                    + "Local development only, never enable in production.");
        }
    }

    @Override
    public boolean isVerificationEnforced() {
        return isBrevoConfigured() || logLinks;
    }

    @Override
    public void sendVerificationEmail(User user, String rawToken) {
        String link = frontendBaseUrl + "/?verifyToken=" + rawToken;
        String subject = "捷運拍照地圖：驗證你的 Email";
        String text = "你好 " + user.getUsername() + "，\n\n"
                + "請點以下連結驗證你的 Email（24 小時內有效）：\n" + link + "\n\n"
                + "如果這不是你本人註冊，請忽略這封信。";
        String html = "<p>你好 " + escapeHtml(user.getUsername()) + "，</p>"
                + "<p>請點以下連結驗證你的 Email（24 小時內有效）：</p>"
                + "<p><a href=\"" + link + "\">驗證 Email</a></p>"
                + "<p>如果這不是你本人註冊，請忽略這封信。</p>";
        deliver(user, subject, text, html, link, "verification");
    }

    @Override
    public void sendPasswordResetEmail(User user, String rawToken) {
        String link = frontendBaseUrl + "/?resetToken=" + rawToken;
        String subject = "捷運拍照地圖：重設你的密碼";
        String text = "你好 " + user.getUsername() + "，\n\n"
                + "請點以下連結重設密碼（1 小時內有效）：\n" + link + "\n\n"
                + "如果這不是你本人操作，請忽略這封信，你的密碼不會被更改。";
        String html = "<p>你好 " + escapeHtml(user.getUsername()) + "，</p>"
                + "<p>請點以下連結重設密碼（1 小時內有效）：</p>"
                + "<p><a href=\"" + link + "\">重設密碼</a></p>"
                + "<p>如果這不是你本人操作，請忽略這封信，你的密碼不會被更改。</p>";
        deliver(user, subject, text, html, link, "password reset");
    }

    private boolean isBrevoConfigured() {
        return !brevoApiKey.isEmpty() && !mailFrom.isEmpty();
    }

    private void deliver(User user, String subject, String text, String html, String link, String kind) {
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            log.warn("Skip {} email for user {}: no email bound", kind, user.getUsername());
            return;
        }
        if (isBrevoConfigured()) {
            sendViaBrevo(user, subject, text, html, kind);
        } else if (logLinks) {
            // 本機開發模式：連結含 token，只在此模式印 log。
            log.info("[MAIL_LOG_LINKS] {} link for {} <{}>: {}", kind, user.getUsername(), user.getEmail(), link);
        } else {
            // 未設定寄信：只警告，絕不印 token / 連結。
            log.warn("Mail not configured, {} email for user {} was not sent", kind, user.getUsername());
        }
    }

    private void sendViaBrevo(User user, String subject, String text, String html, String kind) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sender", Map.of("email", mailFrom, "name", SENDER_NAME));
        payload.put("to", List.of(Map.of("email", user.getEmail(), "name", user.getUsername())));
        payload.put("subject", subject);
        payload.put("htmlContent", html);
        payload.put("textContent", text);

        String body;
        try {
            body = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to build {} email payload for user {}", kind, user.getUsername(), e);
            return;
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BREVO_API_URL))
                .timeout(REQUEST_TIMEOUT)
                .header("api-key", brevoApiKey)
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                // 只記狀態碼，不記回應內容與連結，避免 token 或金鑰相關資訊進 log。
                log.error("Brevo rejected {} email for user {}: HTTP {}", kind, user.getUsername(),
                        response.statusCode());
            }
        } catch (IOException e) {
            log.error("Failed to send {} email for user {} via Brevo", kind, user.getUsername(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Interrupted while sending {} email for user {} via Brevo", kind, user.getUsername(), e);
        }
    }

    private static String stripTrailingSlash(String url) {
        String result = url;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
