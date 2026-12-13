package com.yensf.mrtmap.service;

import com.yensf.mrtmap.model.User;

/**
 * 帳號相關寄信（email 驗證 / 密碼重設）。
 *
 * <p>三種模式（見 BrevoMailService）：
 * <ul>
 *   <li>Brevo API key + 寄件地址都設定：驗證強制，真的寄信。</li>
 *   <li>未設定 Brevo 但 MAIL_LOG_LINKS=true（本機開發）：驗證強制，連結只印 log。</li>
 *   <li>都未設定（CI / 本機預設 / 正式尚未填 key 的過渡）：驗證不強制，
 *       註冊 email 可選且帳號自動已驗證，絕不把 token 印進 log。</li>
 * </ul>
 * 寄信失敗不應擋下註冊等主流程：實作內部吞掉錯誤並寫 log，使用者可重寄。
 */
public interface MailService {

    /** 是否強制 email 驗證（註冊必填 email、新帳號未驗證）。 */
    boolean isVerificationEnforced();

    /** 寄 email 驗證連結（rawToken 只出現在連結裡，資料庫只存雜湊）。 */
    void sendVerificationEmail(User user, String rawToken);

    /** 寄密碼重設連結（rawToken 只出現在連結裡，資料庫只存雜湊）。 */
    void sendPasswordResetEmail(User user, String rawToken);
}
