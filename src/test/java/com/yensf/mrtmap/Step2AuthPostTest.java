package com.yensf.mrtmap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class Step2AuthPostTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String uniqueUsername() {
        return "user-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String registerAndLogin() throws Exception {
        String username = uniqueUsername();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username));
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();
        JsonNode body = objectMapper.readTree(login.getResponse().getContentAsString());
        return body.get("token").asText();
    }


    /** 註冊並登入，回傳 {username, token}，給要驗證上傳者顯示的測試用。 */
    private String[] registerAndLoginUser() throws Exception {
        String username = uniqueUsername();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
        return new String[]{username, token};
    }

    private MockMultipartFile photo(String name) {
        // 真實的最小 JPEG（2x2）：上傳會實際解碼驗證，假檔頭會被擋下。
        return new MockMultipartFile("photo", name, "image/jpeg",
                java.util.Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z"));
    }

    private long uploadPost(String token, long stationId, String filename) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/posts")
                        .file(photo(filename))
                        .param("stationId", String.valueOf(stationId))
                        .param("caption", "test photo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photoUrl").exists())
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.ratingCount").value(0))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void registerThenLoginReturnsJwt() throws Exception {
        registerAndLogin();
    }

    @Test
    void duplicateRegisterReturns409() throws Exception {
        String username = uniqueUsername();
        String body = "{\"username\":\"" + username + "\",\"password\":\"secret123\"}";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        String username = uniqueUsername();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"wrongpass\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unauthenticatedUploadReturns401() throws Exception {
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("a.jpg"))
                        .param("stationId", "1")
                        .param("caption", "no auth"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadToUnknownStationReturns404() throws Exception {
        String token = registerAndLogin();
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("a.jpg"))
                        .param("stationId", "99999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadNonImageReturns400() throws Exception {
        String token = registerAndLogin();
        MockMultipartFile text = new MockMultipartFile("photo", "notes.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/posts")
                        .file(text)
                        .param("stationId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void secondUploadToSameStationReturns400() throws Exception {
        String token = registerAndLogin();
        uploadPost(token, 1, "one.jpg");
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("two.jpg"))
                        .param("stationId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void feedIsPublicAndNewestFirst() throws Exception {
        String token = registerAndLogin();
        long first = uploadPost(token, 2, "first.jpg");
        long second = uploadPost(token, 3, "second.jpg");
        mockMvc.perform(get("/api/feed?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(second))
                .andExpect(jsonPath("$.content[1].id").value(first));
        mockMvc.perform(get("/api/stations/2/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(first));
    }


    @Test
    void postResponsesShowUploaderUsernameOnly() throws Exception {
        String[] user = registerAndLoginUser();
        String username = user[0];
        String token = user[1];
        // 上傳回應就帶上傳者帳號，不帶密碼雜湊等敏感資料。
        MvcResult created = mockMvc.perform(multipart("/api/posts")
                        .file(photo("author.jpg"))
                        .param("stationId", "8")
                        .param("caption", "author test")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();
        long postId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        // 動態牆（公開）看得到上傳者。
        mockMvc.perform(get("/api/feed?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(postId))
                .andExpect(jsonPath("$.content[0].username").value(username))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
        // 車站照片（公開）也看得到上傳者。
        mockMvc.perform(get("/api/stations/8/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(postId))
                .andExpect(jsonPath("$[0].username").value(username))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void duplicateLikeDoesNotDoubleCount() throws Exception {
        String token = registerAndLogin();
        long postId = uploadPost(token, 4, "like.jpg");
        mockMvc.perform(post("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(true))
                .andExpect(jsonPath("$.likeCount").value(1));
        // 階段二改 toggle：第二次按讚是取消，不會重複計數。
        mockMvc.perform(post("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.likeCount").value(0));
        mockMvc.perform(post("/api/posts/" + postId + "/like"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ratingReturnsAverageAndCount() throws Exception {
        String tokenA = registerAndLogin();
        String tokenB = registerAndLogin();
        long postId = uploadPost(tokenA, 5, "rate.jpg");
        // 未評分前平均分為空、0 人評分。
        mockMvc.perform(get("/api/posts/" + postId + "/ratings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ratingCount").value(0));
        // A 評 8 分，B 評 10 分，平均 9.0、2 人。
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":8}")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(8))
                .andExpect(jsonPath("$.averageRating").value(8.0))
                .andExpect(jsonPath("$.ratingCount").value(1));
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":10}")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(9.0))
                .andExpect(jsonPath("$.ratingCount").value(2));
        mockMvc.perform(get("/api/posts/" + postId + "/ratings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(9.0))
                .andExpect(jsonPath("$.ratingCount").value(2));
    }

    @Test
    void sameUserReRatingChangesScoreNotCount() throws Exception {
        String token = registerAndLogin();
        long postId = uploadPost(token, 6, "rerate.jpg");
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":5}")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.ratingCount").value(1));
        // 同一人再評 9 分：改分數，仍是 1 人，平均分變 9.0。
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":9}")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(9))
                .andExpect(jsonPath("$.averageRating").value(9.0))
                .andExpect(jsonPath("$.ratingCount").value(1));
    }

    @Test
    void scoreOutOfRangeReturns400AndUnauthenticatedRateReturns401() throws Exception {
        String token = registerAndLogin();
        long postId = uploadPost(token, 7, "range.jpg");
        // 0 分與 11 分都回 400。
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":0}")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":11}")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        // 未登入評分回 401；評不存在的貼文回 404。
        mockMvc.perform(post("/api/posts/" + postId + "/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":8}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/posts/99999/rate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":8}")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        // 留言端點已移除（登入後請求也找不到該路徑）。
        mockMvc.perform(get("/api/posts/" + postId + "/comments")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadOver10mbReturns400But6mbIsAccepted() throws Exception {
        String token = registerAndLogin();
        // 6MB（超過舊的 5MB 上限）在新上限 10MB 下應可上傳。
        byte[] sixMb = new byte[6 * 1024 * 1024];
        byte[] realJpeg = java.util.Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z");
        System.arraycopy(realJpeg, 0, sixMb, 0, realJpeg.length);
        MockMultipartFile big = new MockMultipartFile("photo", "phone.jpg", "image/jpeg", sixMb);
        mockMvc.perform(multipart("/api/posts")
                        .file(big)
                        .param("stationId", "8")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
        // 超過 10MB 回 400。
        byte[] over = new byte[10 * 1024 * 1024 + 1];
        over[0] = (byte) 0xFF;
        over[1] = (byte) 0xD8;
        MockMultipartFile tooBig = new MockMultipartFile("photo", "huge.jpg", "image/jpeg", over);
        mockMvc.perform(multipart("/api/posts")
                        .file(tooBig)
                        .param("stationId", "8")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }
}
