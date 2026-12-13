package com.yensf.mrtmap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.cache.CacheService;
import com.yensf.mrtmap.repository.PostLikeRepository;
import com.yensf.mrtmap.repository.PostReportRepository;
import com.yensf.mrtmap.repository.PostRepository;
import com.yensf.mrtmap.repository.RatingRepository;
import com.yensf.mrtmap.repository.StationRepository;
import com.yensf.mrtmap.repository.UserRepository;
import com.yensf.mrtmap.service.PostService;
import com.yensf.mrtmap.storage.LocalPhotoStorage;
import com.yensf.mrtmap.storage.MinioPhotoStorage;
import com.yensf.mrtmap.storage.PhotoStorage;
import io.minio.MinioClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 第 3 步測試（2026-12-11）。
 * 驗證方式說明：本機沙箱沒有 Docker，所以無法跑 Testcontainers / 真實 PostgreSQL、Redis、MinIO；
 * 測試用 H2＋本機儲存驗證邏輯，並用會失敗的儲存／連不上的 Redis 驗證降級路徑。
 * 真實 PostgreSQL 的驗證請用 docker compose up 後實際跑一次（見 README）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class Step3InfrastructureTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CacheService cacheService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PostLikeRepository likeRepository;

    @Autowired
    private RatingRepository ratingRepository;

    @Autowired
    private PostReportRepository reportRepository;

    @Autowired
    private StationRepository stationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LocalPhotoStorage localPhotoStorage;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void stationsAndFeedWorkWhenRedisIsDown() throws Exception {
        // 本測試環境沒有 Redis（localhost:6379 連不上），車站清單與動態牆仍要正常回應。
        mockMvc.perform(get("/api/stations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(132));
        mockMvc.perform(get("/api/feed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").exists());
    }

    @Test
    void cacheServiceDegradesToNullWhenRedisIsDown() {
        assertNull(cacheService.get("stations:all"));
        assertNull(cacheService.getLong("post:1:likes"));
        assertNull(cacheService.getDouble("post:1:ratingAvg"));
        // put / evict 在 Redis 壞了時不能拋例外。
        cacheService.put("x", "y");
        cacheService.putLong("x", 1L);
        cacheService.evict("x");
        cacheService.evictPattern("feed:");
        cacheService.invalidatePost(1L);
    }

    @Test
    void uploadFallsBackToLocalStorageWhenPrimaryStorageFails() throws Exception {
        // 主要儲存（模擬 MinIO 掛掉）永遠拋錯，上傳仍要成功，且 photoUrl 走本機 /uploads/。
        PhotoStorage failingPrimary = (objectName, bytes, contentType) -> {
            throw new RuntimeException("MinIO down (simulated)");
        };
        Path tempDir = Files.createTempDirectory("mrt-fallback-test");
        PostService service = new PostService(postRepository, likeRepository, ratingRepository, reportRepository,
                stationRepository, userRepository, failingPrimary,
                new LocalPhotoStorage(tempDir.toString()), cacheService, objectMapper);

        String username = "fallback-" + System.nanoTime();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        var response = service.createPost(username, 1L, "fallback test",
                java.util.List.of(new MockMultipartFile("photos", "a.jpg", "image/jpeg",
                        java.util.Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z"))));
        assertTrue(response.photoUrl().startsWith("/uploads/"),
                "MinIO 失敗時應退回本機儲存，實際 photoUrl=" + response.photoUrl());
        assertTrue(Files.exists(tempDir.resolve(response.photoUrl().substring("/uploads/".length()))));
    }

    @Test
    void minioStorageThrowsWhenMinioIsUnreachable() {
        // MinIO client 指到本機 9000（沒服務），store 應拋錯，讓上層觸發本機備援。
        MinioClient client = MinioClient.builder()
                .endpoint("http://localhost:9000")
                .credentials("minioadmin", "minioadmin")
                .build();
        MinioPhotoStorage storage = new MinioPhotoStorage(client, "mrt-photos",
                "http://localhost:9000/mrt-photos");
        assertThrows(Exception.class, () -> storage.store("x.jpg", new byte[]{1, 2, 3}, "image/jpeg"));
    }

    @Test
    void dockerComposeDefinesAllFourServices() throws Exception {
        Path compose = Path.of("docker-compose.yml");
        String text = Files.readString(compose);
        assertTrue(text.contains("\n  app:\n"), "docker-compose.yml 應含 app 服務");
        assertTrue(text.contains("\n  postgres:\n"), "docker-compose.yml 應含 postgres 服務");
        assertTrue(text.contains("\n  redis:\n"), "docker-compose.yml 應含 redis 服務");
        assertTrue(text.contains("\n  minio:\n"), "docker-compose.yml 應含 minio 服務");
        assertTrue(text.contains("\n  frontend:\n"), "docker-compose.yml 應含 frontend 服務（一鍵完整網站）");
        assertTrue(text.contains("DEMO_SEED_ENABLED"), "docker-compose.yml 應設定 demo 種子開關");
        assertTrue(text.contains("postgres:16"), "docker-compose.yml 應含 postgres:16");
        assertTrue(text.contains("redis:7"), "docker-compose.yml 應含 redis:7");
        // MinIO 官方映像已從 Docker Hub 移除，改用 S3 相容的社群 fork Silo
        assertTrue(text.contains("image: pgsty/silo:"), "docker-compose.yml 物件儲存應使用 Silo 映像");
        assertTrue(text.contains("SPRING_DATASOURCE_URL"), "docker-compose.yml 應設定 PostgreSQL 連線");
        assertTrue(text.contains("STORAGE_TYPE: minio"), "docker-compose.yml 應設定儲存為 minio");
    }

    @Test
    void mainConfigDefaultsToPostgresAndMinioWhileTestsUseH2() throws Exception {
        String main = Files.readString(Path.of("src/main/resources/application.properties"));
        assertTrue(main.contains("jdbc:postgresql://"), "正式設定預設應走 PostgreSQL");
        assertTrue(main.contains("app.storage.type=${STORAGE_TYPE:minio}"), "正式設定預設儲存應為 minio");
        String test = Files.readString(Path.of("src/test/resources/application.properties"));
        assertTrue(test.contains("jdbc:h2:mem:"), "測試設定應走 H2");
        assertTrue(test.contains("app.storage.type=local"), "測試設定儲存應為本機");
    }
}
