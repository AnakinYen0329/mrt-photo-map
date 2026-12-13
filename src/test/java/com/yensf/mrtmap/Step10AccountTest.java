package com.yensf.mrtmap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.UserRepository;
import com.yensf.mrtmap.service.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 第 10 步：帳號專業化（email 驗證、refresh token 輪替、忘記/重設/改密碼、舊帳號相容）。
 * 用 mock MailService 模擬「寄信強制」模式並擷取原始 token，不真的寄信；
 * 預設（未設定寄信）模式由既有測試覆蓋：註冊無 email 自動已驗證。
 * 每個測試用 unique username/email，車站用 50-55 區段避免污染其他測試的斷言。
 */
@SpringBootTest
@AutoConfigureMockMvc
class Step10AccountTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private MailService mailService;

    /** username -> 最近一次寄出的驗證 token。 */
    private final Map<String, String> verifyTokens = new ConcurrentHashMap<>();
    /** username -> 最近一次寄出的重設 token。 */
    private final Map<String, String> resetTokens = new ConcurrentHashMap<>();
    private final List<String> resetTokenHistory = Collections.synchronizedList(new ArrayList<>());

    @BeforeEach
    void setUpMailMock() {
        verifyTokens.clear();
        resetTokens.clear();
        resetTokenHistory.clear();
        when(mailService.isVerificationEnforced()).thenReturn(true);
        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            String rawToken = invocation.getArgument(1);
            verifyTokens.put(user.getUsername(), rawToken);
            return null;
        }).when(mailService).sendVerificationEmail(any(User.class), anyString());
        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            String rawToken = invocation.getArgument(1);
            resetTokens.put(user.getUsername(), rawToken);
            resetTokenHistory.add(rawToken);
            return null;
        }).when(mailService).sendPasswordResetEmail(any(User.class), anyString());
    }

    private String uniqueUsername() {
        return "acct-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private MvcResult registerRaw(String username, String email, String password) throws Exception {
        String body = email == null
                ? "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"
                : "{\"username\":\"" + username + "\",\"email\":\"" + email
                        + "\",\"password\":\"" + password + "\"}";
        return mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();
    }

    /** 註冊（強制模式需 email）並斷言 201 + 未驗證，回傳 username。 */
    private String registerUnverified(String username, String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"email\":\"" + email
                                + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.emailVerified").value(false));
        return username;
    }

    private JsonNode login(String identifier, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + identifier + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    /** 註冊 + 驗證 email + 登入，回傳 {username, email, accessToken, refreshToken}。 */
    private String[] registerVerifiedAndLogin() throws Exception {
        String username = uniqueUsername();
        String email = username + "@example.com";
        registerUnverified(username, email);
        verifyEmail(verifyTokens.get(username));
        JsonNode login = login(username, "secret123");
        return new String[]{username, email, login.get("token").asText(),
                login.get("refreshToken").asText()};
    }

    private void verifyEmail(String rawToken) throws Exception {
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    private MockMultipartFile photo(String name) {
        // 真實的最小 JPEG（同 Step2）：上傳會實際解碼驗證。
        return new MockMultipartFile("photo", name, "image/jpeg",
                Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z"));
    }

    private long upload(String accessToken, long stationId) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/posts")
                        .file(photo("acct.jpg"))
                        .param("stationId", String.valueOf(stationId))
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private MvcResult refreshRaw(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andReturn();
    }

    @Test
    void unverifiedUserBlockedUntilEmailVerified() throws Exception {
        String[] owner = registerVerifiedAndLogin();
        long postId = upload(owner[2], 50);

        String username = uniqueUsername();
        // email 混合大小寫註冊，回應與儲存都正規化為小寫。
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"email\":\""
                                + username.toUpperCase() + "@Example.COM\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(username + "@example.com"))
                .andExpect(jsonPath("$.emailVerified").value(false));

        JsonNode login = login(username, "secret123");
        String accessToken = login.get("token").asText();
        assertEquals(false, login.get("emailVerified").asBoolean());

        // 未驗證：上傳 / 按讚 / 評分 / 追蹤全回 403，訊息含 Email not verified。
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("blocked.jpg"))
                        .param("stationId", "51")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value(containsString("Email not verified")));
        mockMvc.perform(post("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value(containsString("Email not verified")));
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":8}")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value(containsString("Email not verified")));
        mockMvc.perform(post("/api/me/follows/53")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value(containsString("Email not verified")));

        // 驗證後全部放行。
        verifyEmail(verifyTokens.get(username));
        upload(accessToken, 51);
        mockMvc.perform(post("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":8}")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/me/follows/53")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.email").value(username + "@example.com"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void registerWithoutEmailRejectedWhenVerificationEnforced() throws Exception {
        MvcResult noEmail = registerRaw(uniqueUsername(), null, "secret123");
        assertEquals(400, noEmail.getResponse().getStatus());
        MvcResult badEmail = registerRaw(uniqueUsername(), "not-an-email", "secret123");
        assertEquals(400, badEmail.getResponse().getStatus());
    }

    @Test
    void duplicateEmailAndUsernameReturnSeparate409() throws Exception {
        String username = uniqueUsername();
        String email = username + "@example.com";
        registerUnverified(username, email);

        // email 重複（不同大小寫也算重複，正規化後比對）。
        MvcResult duplicateEmail = registerRaw(uniqueUsername(), email.toUpperCase(), "secret123");
        assertEquals(409, duplicateEmail.getResponse().getStatus());
        assertEquals(true, duplicateEmail.getResponse().getContentAsString().contains("Email"));

        MvcResult duplicateUsername = registerRaw(username, uniqueUsername() + "@example.com", "secret123");
        assertEquals(409, duplicateUsername.getResponse().getStatus());
        assertEquals(true, duplicateUsername.getResponse().getContentAsString().contains("Username"));
    }

    @Test
    void verificationTokenReuseReturns400() throws Exception {
        String username = uniqueUsername();
        registerUnverified(username, username + "@example.com");
        String rawToken = verifyTokens.get(username);
        verifyEmail(rawToken);
        // 一次性：同 token 再用回 400；亂填 token 也回 400。
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"bogus-token\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resendVerificationRateLimitedAndOldTokenInvalidated() throws Exception {
        String username = uniqueUsername();
        registerUnverified(username, username + "@example.com");
        String firstToken = verifyTokens.get(username);
        String accessToken = login(username, "secret123").get("token").asText();

        // 重寄 3 次都成功，每次新 token 作廢舊的。
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/auth/resend-verification")
                            .header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").exists());
        }
        String latestToken = verifyTokens.get(username);
        assertNotEquals(firstToken, latestToken);
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + firstToken + "\"}"))
                .andExpect(status().isBadRequest());

        // 第 4 次重寄超過每小時 3 次上限，回 429。
        mockMvc.perform(post("/api/auth/resend-verification")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isTooManyRequests());

        // 用最新 token 驗證成功；已驗證再重寄回訊息說明（不吃限流）。
        verifyEmail(latestToken);
        mockMvc.perform(post("/api/auth/resend-verification")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("already verified")));
    }

    @Test
    void loginWithEmailWorks() throws Exception {
        String[] user = registerVerifiedAndLogin();
        JsonNode login = login(user[1].toUpperCase(), "secret123");
        assertEquals(user[0], login.get("username").asText());
        assertEquals(user[1], login.get("email").asText());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user[1] + "\",\"password\":\"wrongpass\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesAndReuseRevokesAll() throws Exception {
        String[] user = registerVerifiedAndLogin();
        String refresh1 = user[3];

        MvcResult refreshed = refreshRaw(refresh1);
        assertEquals(200, refreshed.getResponse().getStatus());
        JsonNode body = objectMapper.readTree(refreshed.getResponse().getContentAsString());
        String refresh2 = body.get("refreshToken").asText();
        assertNotEquals(refresh1, refresh2);
        assertEquals(user[0], body.get("username").asText());

        // 已輪替撤銷的舊 token 再用：401，且竊取偵測撤銷全部，refresh2 也失效。
        assertEquals(401, refreshRaw(refresh1).getResponse().getStatus());
        assertEquals(401, refreshRaw(refresh2).getResponse().getStatus());

        // 帳號本身沒被鎖，重新登入可拿到新 refresh token。
        JsonNode relogin = login(user[0], "secret123");
        assertEquals(200, refreshRaw(relogin.get("refreshToken").asText()).getResponse().getStatus());
    }

    @Test
    void logoutRevokesRefreshTokenIdempotently() throws Exception {
        String[] user = registerVerifiedAndLogin();
        String refreshToken = user[3];
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isNoContent());
        assertEquals(401, refreshRaw(refreshToken).getResponse().getStatus());
        // 冪等：重複登出、不存在的 token 都回 204。
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"unknown-token\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void forgotPasswordGenericAndResetInvalidatesRefresh() throws Exception {
        String[] user = registerVerifiedAndLogin();
        String refreshBeforeReset = user[3];

        // 不存在的 email 與存在的 email 回應完全相同（防列舉）。
        MvcResult unknown = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + uniqueUsername() + "@example.com\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MvcResult known = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user[1] + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(unknown.getResponse().getContentAsString(),
                known.getResponse().getContentAsString());

        String resetToken = resetTokens.get(user[0]);
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"bogus-token\",\"newPassword\":\"newsecret456\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + resetToken + "\",\"newPassword\":\"newsecret456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());

        // 重設後舊 refresh 失效、舊密碼不能登入、新密碼可以；token 一次性。
        assertEquals(401, refreshRaw(refreshBeforeReset).getResponse().getStatus());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user[0] + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isUnauthorized());
        login(user[0], "newsecret456");
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + resetToken + "\",\"newPassword\":\"another456\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordRateLimitSilentlyStopsSending() throws Exception {
        String[] user = registerVerifiedAndLogin();
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + user[1] + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").exists());
        }
        // 每小時 3 次上限：第 4 次仍回 generic，但沒有真的寄出。
        assertEquals(3, resetTokenHistory.size());
    }

    @Test
    void changePasswordRevokesOtherRefreshTokens() throws Exception {
        String[] user = registerVerifiedAndLogin();
        String keepRefresh = user[3];
        String accessToken = user[2];
        String otherRefresh = login(user[0], "secret123").get("refreshToken").asText();

        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + accessToken)
                        .content("{\"currentPassword\":\"wrongpass\",\"newPassword\":\"newsecret456\","
                                + "\"refreshToken\":\"" + keepRefresh + "\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + accessToken)
                        .content("{\"currentPassword\":\"secret123\",\"newPassword\":\"newsecret456\","
                                + "\"refreshToken\":\"" + keepRefresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());

        // 保留的那個還能用；其他裝置 refresh 已失效。
        // 注意順序：已撤銷 token 再被使用會觸發竊取偵測撤銷全部，所以先驗保留的。
        assertEquals(200, refreshRaw(keepRefresh).getResponse().getStatus());
        assertEquals(401, refreshRaw(otherRefresh).getResponse().getStatus());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user[0] + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isUnauthorized());
        login(user[0], "newsecret456");
    }

    @Test
    void legacyUserWithoutEmailCanLoginUploadAndBindEmail() throws Exception {
        // 模擬舊帳號：直接存無 email 的 user（emailVerified 預設 true）。
        String username = uniqueUsername();
        userRepository.save(new User(username, passwordEncoder.encode("secret123")));

        JsonNode login = login(username, "secret123");
        String accessToken = login.get("token").asText();
        assertEquals(true, login.get("emailVerified").asBoolean());
        assertEquals(true, login.get("email").isNull());

        // 舊帳號不被鎖死：可上傳、可追蹤。
        upload(accessToken, 52);
        mockMvc.perform(post("/api/me/follows/54")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        // 無 email 重寄驗證信回 400；綁定 email 後變未驗證，驗證前上傳被擋、驗證後放行。
        mockMvc.perform(post("/api/auth/resend-verification")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isBadRequest());
        String email = username + "@example.com";
        mockMvc.perform(post("/api/auth/email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + accessToken)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.emailVerified").value(false));
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("bound.jpg"))
                        .param("stationId", "55")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());
        verifyEmail(verifyTokens.get(username));
        upload(accessToken, 55);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void bindEmailTakenByAnotherUserReturns409() throws Exception {
        String[] owner = registerVerifiedAndLogin();
        String[] other = registerVerifiedAndLogin();
        mockMvc.perform(post("/api/auth/email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + other[2])
                        .content("{\"email\":\"" + owner[1] + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(containsString("Email")));
    }

    @Test
    void protectedAuthEndpointsRequireLogin() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/resend-verification")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"someone@example.com\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"secret123\",\"newPassword\":\"newsecret456\"}"))
                .andExpect(status().isUnauthorized());
    }
}
