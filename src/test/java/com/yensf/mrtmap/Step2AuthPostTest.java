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

    private MockMultipartFile photo(String name) {
        // 最小合法 JPEG 檔頭即可通過內容型別檢查；不需真實圖片。
        return new MockMultipartFile("photo", name, "image/jpeg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3});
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
    void thirdUploadToSameStationReturns400() throws Exception {
        String token = registerAndLogin();
        uploadPost(token, 1, "one.jpg");
        uploadPost(token, 1, "two.jpg");
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("three.jpg"))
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
    void duplicateLikeDoesNotDoubleCount() throws Exception {
        String token = registerAndLogin();
        long postId = uploadPost(token, 4, "like.jpg");
        mockMvc.perform(post("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(1));
        // 第二次按讚：冪等 no-op，讚數仍為 1。
        mockMvc.perform(post("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(1));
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
        sixMb[0] = (byte) 0xFF;
        sixMb[1] = (byte) 0xD8;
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
