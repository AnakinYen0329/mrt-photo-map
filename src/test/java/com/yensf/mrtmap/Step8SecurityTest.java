package com.yensf.mrtmap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.security.JwtService;
import com.yensf.mrtmap.security.RateLimiter;
import com.yensf.mrtmap.service.PostService;
import com.yensf.mrtmap.storage.LocalPhotoStorage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 第 8 步：部署前安全檢查的回歸測試（2026-12-12）。
 * 上傳內容驗證、caption/分頁上限、CORS 白名單、安全標頭、帳密驗證、rate limit、
 * JWT secret 強度、WebP EXIF 移除、本機儲存路徑穿越。
 */
@SpringBootTest
@AutoConfigureMockMvc
class Step8SecurityTest {

    private static final byte[] REAL_JPEG = Base64.getDecoder().decode(
            "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String registerAndLogin() throws Exception {
        String username = "sec-" + System.nanoTime();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void htmlRenamedToJpgIsRejected() throws Exception {
        String token = registerAndLogin();
        MockMultipartFile fake = new MockMultipartFile("photos", "evil.jpg", "image/jpeg",
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/posts").file(fake)
                        .param("stationId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void jpegContentWithPngExtensionIsRejected() throws Exception {
        String token = registerAndLogin();
        MockMultipartFile mismatch = new MockMultipartFile("photos", "photo.png", "image/png", REAL_JPEG);
        mockMvc.perform(multipart("/api/posts").file(mismatch)
                        .param("stationId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void captionOver500CharsIsRejected() throws Exception {
        String token = registerAndLogin();
        MockMultipartFile photo = new MockMultipartFile("photos", "a.jpg", "image/jpeg", REAL_JPEG);
        mockMvc.perform(multipart("/api/posts").file(photo)
                        .param("stationId", "1")
                        .param("caption", "x".repeat(501))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void feedSizeIsCappedAndNegativePageRejected() throws Exception {
        mockMvc.perform(get("/api/feed").param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
        mockMvc.perform(get("/api/feed").param("page", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void corsOnlyAllowsWhitelistedOrigin() throws Exception {
        mockMvc.perform(options("/api/feed")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        MvcResult evil = mockMvc.perform(options("/api/feed")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andReturn();
        assertEquals(null, evil.getResponse().getHeader("Access-Control-Allow-Origin"));
    }

    @Test
    void securityHeadersPresent() throws Exception {
        mockMvc.perform(get("/api/stations"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Content-Security-Policy"));
    }

    @Test
    void shortPasswordAndSpacedUsernameRejected() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sec-short-pw\",\"password\":\"1234567\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bad name\",\"password\":\"secret123\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rateLimiterBlocksAfterLimit() {
        RateLimiter limiter = new RateLimiter(2, 2, 1);
        assertTrue(limiter.tryRegister("1.2.3.4"));
        assertTrue(limiter.tryRegister("1.2.3.4"));
        assertFalse(limiter.tryRegister("1.2.3.4"));
        assertTrue(limiter.tryUpload("alice"));
        assertFalse(limiter.tryUpload("alice"));
        limiter.recordLoginFailure("1.2.3.4", "alice");
        assertFalse(limiter.isLoginLocked("1.2.3.4", "alice"));
        limiter.recordLoginFailure("1.2.3.4", "alice");
        assertTrue(limiter.isLoginLocked("1.2.3.4", "alice"));
        limiter.clearLoginFailures("1.2.3.4", "alice");
        assertFalse(limiter.isLoginLocked("1.2.3.4", "alice"));
    }

    @Test
    void jwtServiceRejectsShortSecret() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[16]);
        assertThrows(IllegalStateException.class, () -> new JwtService(shortSecret, 1000));
        assertThrows(IllegalStateException.class, () -> new JwtService("not-base64!!", 1000));
    }

    @Test
    void webpExifChunkIsStripped() throws Exception {
        ByteArrayOutputStream webp = new ByteArrayOutputStream();
        webp.write("RIFF".getBytes(StandardCharsets.US_ASCII));
        webp.write(new byte[4]); // size，稍後不驗證
        webp.write("WEBP".getBytes(StandardCharsets.US_ASCII));
        writeChunk(webp, "VP8 ", new byte[]{1, 2, 3, 4});
        writeChunk(webp, "EXIF", "GPS-DATA".getBytes(StandardCharsets.US_ASCII));
        byte[] stripped = PostService.stripWebpMetadata(webp.toByteArray());
        String asText = new String(stripped, StandardCharsets.US_ASCII);
        assertFalse(asText.contains("EXIF"));
        assertFalse(asText.contains("GPS-DATA"));
        assertTrue(asText.contains("VP8 "));
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) throws Exception {
        out.write(type.getBytes(StandardCharsets.US_ASCII));
        out.write(data.length);
        out.write(0);
        out.write(0);
        out.write(0);
        out.write(data);
        if (data.length % 2 == 1) {
            out.write(0);
        }
    }

    @Test
    void localStorageRejectsPathTraversal() throws Exception {
        LocalPhotoStorage storage = new LocalPhotoStorage(
                Files.createTempDirectory("mrt-sec-test").toString());
        assertThrows(IllegalArgumentException.class,
                () -> storage.store("../evil.jpg", new byte[]{1}, "image/jpeg"));
    }
}
