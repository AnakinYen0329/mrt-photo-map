package com.yensf.mrtmap;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 追蹤車站與個人頁：需登入、冪等、與帳號綁定、個人頁只顯示自己的貼文。 */
@SpringBootTest
@AutoConfigureMockMvc
class Step7FollowProfileTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String[] registerAndLogin() throws Exception {
        String username = "user-" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        return new String[]{username, login(username)};
    }

    private String login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private long uploadPost(String token, long stationId) throws Exception {
        MockMultipartFile photo = new MockMultipartFile("photo", "p.jpg", "image/jpeg",
                java.util.Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z"));
        MvcResult result = mockMvc.perform(multipart("/api/posts")
                        .file(photo)
                        .param("stationId", String.valueOf(stationId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void unauthenticatedFollowAndProfileReturn401() throws Exception {
        mockMvc.perform(post("/api/me/follows/40")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/me/follows/40")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/me/follows")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/me/profile")).andExpect(status().isUnauthorized());
    }

    @Test
    void followIsIdempotentAndPersistsAfterRelogin() throws Exception {
        String[] user = registerAndLogin();
        String token = user[1];
        mockMvc.perform(post("/api/me/follows/40").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stationId").value(40))
                .andExpect(jsonPath("$.following").value(true));
        // 重複追蹤不產生重複紀錄。
        mockMvc.perform(post("/api/me/follows/40").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true));
        // 重新登入（新 token）追蹤狀態仍在。
        String newToken = login(user[0]);
        mockMvc.perform(get("/api/me/follows").header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].stationId").value(40));
    }

    @Test
    void unfollowIsIdempotent() throws Exception {
        String token = registerAndLogin()[1];
        mockMvc.perform(post("/api/me/follows/41").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/me/follows/41").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false));
        mockMvc.perform(delete("/api/me/follows/41").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false));
        mockMvc.perform(get("/api/me/follows").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void followUnknownStationReturns404() throws Exception {
        String token = registerAndLogin()[1];
        mockMvc.perform(post("/api/me/follows/99999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/me/follows/99999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void profileShowsOnlyMyPostsAndFollowedStationPosts() throws Exception {
        String[] me = registerAndLogin();
        String[] other = registerAndLogin();
        long myPost = uploadPost(me[1], 42);
        long otherPostAtFollowed = uploadPost(other[1], 40);
        uploadPost(other[1], 41); // 沒追蹤的站，不應出現在追蹤車站最新照片
        mockMvc.perform(post("/api/me/follows/40").header("Authorization", "Bearer " + me[1]))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/me/profile").header("Authorization", "Bearer " + me[1]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(me[0]))
                .andExpect(jsonPath("$.myPosts", hasSize(1)))
                .andExpect(jsonPath("$.myPosts[0].id").value(myPost))
                .andExpect(jsonPath("$.myPosts[0].username").value(me[0]))
                .andExpect(jsonPath("$.followedStations", hasSize(1)))
                .andExpect(jsonPath("$.followedStations[0].stationId").value(40))
                .andExpect(jsonPath("$.followedStationPosts[0].id").value(otherPostAtFollowed))
                .andExpect(jsonPath("$.followedStationPosts[0].username").value(other[0]));
    }

    @Test
    void profileEmptyStateReturnsEmptyLists() throws Exception {
        String[] user = registerAndLogin();
        mockMvc.perform(get("/api/me/profile").header("Authorization", "Bearer " + user[1]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myPosts", hasSize(0)))
                .andExpect(jsonPath("$.followedStations", hasSize(0)))
                .andExpect(jsonPath("$.followedStationPosts", hasSize(0)));
    }

    @Test
    void transferStationSameNameCountsAsOneStation() throws Exception {
        // 大安有兩筆 entry：id 9（文湖線 BR09,R05）與 id 110（淡水信義線 R05）。
        String[] me = registerAndLogin();
        String[] other = registerAndLogin();
        long postAtSecondEntry = uploadPost(other[1], 110);
        mockMvc.perform(post("/api/me/follows/9").header("Authorization", "Bearer " + me[1]))
                .andExpect(status().isOk());
        // 追蹤同名另一 entry 不重複。
        mockMvc.perform(post("/api/me/follows/110").header("Authorization", "Bearer " + me[1]))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/me/profile").header("Authorization", "Bearer " + me[1]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followedStations", hasSize(1)))
                .andExpect(jsonPath("$.followedStationPosts[0].id").value(postAtSecondEntry));
        // 從另一 entry 取消追蹤也有效。
        mockMvc.perform(delete("/api/me/follows/110").header("Authorization", "Bearer " + me[1]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false));
        mockMvc.perform(get("/api/me/follows").header("Authorization", "Bearer " + me[1]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
