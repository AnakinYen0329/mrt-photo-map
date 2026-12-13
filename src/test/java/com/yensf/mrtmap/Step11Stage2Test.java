package com.yensf.mrtmap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.service.DemoSeedService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 階段二測試（2026-12-13）：刪自己的貼文（連照片物件）、編輯說明、取消按讚、
 * 動態牆排序（最新/最高分/最多讚）、檢舉達門檻自動隱藏、管理員審核
 * （ADMIN_USERNAME 測試設定為 admin-test）、Swagger 文件、demo 種子冪等。
 */
@SpringBootTest
@AutoConfigureMockMvc
class Step11Stage2Test {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String uniqueUsername() {
        return "user-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String registerAndLogin(String username) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        return login(username);
    }

    private String login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String registerAndLogin() throws Exception {
        return registerAndLogin(uniqueUsername());
    }

    private MockMultipartFile photo(String name) {
        return new MockMultipartFile("photos", name, "image/jpeg",
                java.util.Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z"));
    }

    private JsonNode uploadPost(String token, long stationId, String caption) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/posts")
                        .file(photo("stage2.jpg"))
                        .param("stationId", String.valueOf(stationId))
                        .param("caption", caption)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    @Test
    void authorCanEditCaptionOthersCannot() throws Exception {
        String author = registerAndLogin();
        String other = registerAndLogin();
        long postId = uploadPost(author, 11, "old caption").get("id").asLong();

        mockMvc.perform(patch("/api/posts/" + postId)
                        .header("Authorization", "Bearer " + other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caption\":\"hijacked\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/posts/" + postId)
                        .header("Authorization", "Bearer " + author)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caption\":\"new caption\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caption").value("new caption"));
        mockMvc.perform(patch("/api/posts/" + postId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caption\":\"anon\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authorCanDeletePostAndPhotoObjectOthersCannot() throws Exception {
        String author = registerAndLogin();
        String other = registerAndLogin();
        JsonNode post = uploadPost(author, 12, "to delete");
        long postId = post.get("id").asLong();
        String photoUrl = post.get("photoUrl").asText();
        assertTrue(photoUrl.startsWith("/uploads/"), "測試走本機儲存，photoUrl=" + photoUrl);
        // 照片檔存在且可讀。
        mockMvc.perform(get(photoUrl)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/posts/" + postId)
                        .header("Authorization", "Bearer " + other))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/posts/" + postId)
                        .header("Authorization", "Bearer " + author))
                .andExpect(status().isNoContent());
        // 貼文與照片物件都沒了。
        mockMvc.perform(get("/api/posts/" + postId + "/ratings"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(photoUrl)).andExpect(status().isNotFound());
        // 刪除後同站名額釋放，可再上傳。
        uploadPost(author, 12, "again");
    }

    @Test
    void unlikeIsIdempotentAndFeedShowsLikedByMe() throws Exception {
        String author = registerAndLogin();
        String fan = registerAndLogin();
        long postId = uploadPost(author, 13, "like me").get("id").asLong();

        mockMvc.perform(post("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + fan))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(true))
                .andExpect(jsonPath("$.likeCount").value(1));
        // 登入者看動態牆：likedByMe=true；未登入：false。
        mockMvc.perform(get("/api/feed?size=50").header("Authorization", "Bearer " + fan))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"likedByMe\":true")));
        mockMvc.perform(delete("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + fan))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.likeCount").value(0));
        // 再取消一次冪等。
        mockMvc.perform(delete("/api/posts/" + postId + "/like")
                        .header("Authorization", "Bearer " + fan))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(0));
    }

    @Test
    void feedSortTopAndLikes() throws Exception {
        String authorA = registerAndLogin();
        String authorB = registerAndLogin();
        String voter = registerAndLogin();
        long lowPost = uploadPost(authorA, 14, "low").get("id").asLong();
        long highPost = uploadPost(authorB, 15, "high").get("id").asLong();
        mockMvc.perform(post("/api/posts/" + lowPost + "/rate")
                        .header("Authorization", "Bearer " + voter)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":2}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/posts/" + highPost + "/rate")
                        .header("Authorization", "Bearer " + voter)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":10}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/posts/" + lowPost + "/like")
                        .header("Authorization", "Bearer " + voter))
                .andExpect(status().isOk());

        // 最高分：high 在 low 之前（其他測試的貼文可能也在牆上，只比相對順序）。
        String top = mockMvc.perform(get("/api/feed?sort=top&size=50"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(top.indexOf("\"id\":" + highPost) < top.indexOf("\"id\":" + lowPost),
                "最高分排序應把高分貼文排前面");
        // 最多讚：low（1 讚）在 high（0 讚）之前。
        String likes = mockMvc.perform(get("/api/feed?sort=likes&size=50"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(likes.indexOf("\"id\":" + lowPost) < likes.indexOf("\"id\":" + highPost),
                "最多讚排序應把多讚貼文排前面");
        mockMvc.perform(get("/api/feed?sort=bogus"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportThresholdAutoHidesAndAdminCanRestore() throws Exception {
        String author = registerAndLogin();
        long postId = uploadPost(author, 16, "spammy").get("id").asLong();

        // 不能檢舉自己的。
        mockMvc.perform(post("/api/posts/" + postId + "/report")
                        .header("Authorization", "Bearer " + author)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"SPAM\"}"))
                .andExpect(status().isBadRequest());

        String r1 = registerAndLogin();
        mockMvc.perform(post("/api/posts/" + postId + "/report")
                        .header("Authorization", "Bearer " + r1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"SPAM\",\"details\":\"廣告\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportCount").value(1))
                .andExpect(jsonPath("$.hidden").value(false));
        // 同一人重複檢舉 409。
        mockMvc.perform(post("/api/posts/" + postId + "/report")
                        .header("Authorization", "Bearer " + r1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"SPAM\"}"))
                .andExpect(status().isConflict());
        // 理由不合法 400。
        String r2 = registerAndLogin();
        mockMvc.perform(post("/api/posts/" + postId + "/report")
                        .header("Authorization", "Bearer " + r2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"BECAUSE\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/posts/" + postId + "/report")
                        .header("Authorization", "Bearer " + r2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"INAPPROPRIATE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(false));
        String r3 = registerAndLogin();
        mockMvc.perform(post("/api/posts/" + postId + "/report")
                        .header("Authorization", "Bearer " + r3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"OTHER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportCount").value(3))
                .andExpect(jsonPath("$.hidden").value(true));

        // 隱藏後公開端點 404，作者個人頁仍看得到且標 hidden。
        mockMvc.perform(get("/api/posts/" + postId + "/ratings"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/me/profile").header("Authorization", "Bearer " + author))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"hidden\":true")));

        // 非管理員不能看審核清單，未登入 401。
        mockMvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + r1))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/reports"))
                .andExpect(status().isUnauthorized());

        // 管理員（測試設定 ADMIN_USERNAME=admin-test）看得到檢舉並恢復貼文。
        String admin = registerAndLogin("admin-test");
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(true));
        mockMvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"postId\":" + postId)));
        mockMvc.perform(post("/api/admin/posts/" + postId + "/restore")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(false));
        mockMvc.perform(get("/api/posts/" + postId + "/ratings"))
                .andExpect(status().isOk());
        // 管理員也可直接下架。
        mockMvc.perform(post("/api/admin/posts/" + postId + "/hide")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(true));
        mockMvc.perform(get("/api/posts/" + postId + "/ratings"))
                .andExpect(status().isNotFound());
    }

    @Test
    void swaggerDocsArePublic() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/feed")))
                .andExpect(content().string(containsString("/api/admin/reports")));
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void demoSeedIsIdempotent(@Autowired com.yensf.mrtmap.repository.UserRepository userRepository,
                               @Autowired com.yensf.mrtmap.repository.StationRepository stationRepository,
                               @Autowired com.yensf.mrtmap.repository.PostRepository postRepository,
                               @Autowired org.springframework.security.crypto.password.PasswordEncoder passwordEncoder,
                               @Autowired com.yensf.mrtmap.storage.LocalPhotoStorage localPhotoStorage)
            throws Exception {
        // 直接實例化種子服務（正式啟用靠 app.demo-seed.enabled，測試預設關閉）。
        DemoSeedService seed = new DemoSeedService(userRepository, stationRepository, postRepository,
                passwordEncoder, localPhotoStorage, localPhotoStorage, "docs/images/examples");
        seed.run(null);
        // 只比 user id：Post.user 是 LAZY proxy，session 外存取 username 會 LazyInitialization。
        Long demoUserId = userRepository.findByUsername("demo").orElseThrow().getId();
        long firstCount = postRepository.findAll().stream()
                .filter(p -> demoUserId.equals(p.getUser().getId())).count();
        assertTrue(firstCount >= 4, "demo 種子應建立 4 篇範例貼文，實際 " + firstCount);
        seed.run(null);
        long secondCount = postRepository.findAll().stream()
                .filter(p -> demoUserId.equals(p.getUser().getId())).count();
        org.junit.jupiter.api.Assertions.assertEquals(firstCount, secondCount,
                "重跑種子不應重複建立");
        // demo 帳號可登入（本機示範密碼）。
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"demo\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token").asText().length() > 10);
    }
}
