package com.yensf.mrtmap.service;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.PostRepository;
import com.yensf.mrtmap.repository.StationRepository;
import com.yensf.mrtmap.repository.UserRepository;
import com.yensf.mrtmap.storage.LocalPhotoStorage;
import com.yensf.mrtmap.storage.PhotoStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * Demo 種子資料（clone 重現用，階段二）：docker compose 啟動時建立
 * demo 帳號與 4 張範例照片貼文（淡水/圓山/台北101/世貿/國父紀念館，
 * 用 repo 內 docs/images/examples 的作者範例照），讓別人 clone 後
 * 動態牆不是空的、能立刻看到效果。
 *
 * <p>只在 {@code app.demo-seed.enabled=true}（compose 設定）時啟用，
 * 正式環境預設關閉——demo 帳號密碼是公開已知的本機示範密碼，
 * 絕對不要在公開站開啟。冪等：demo 已有該站照片就跳過，重啟不重複建立。
 * 照片經主要儲存（compose 的 MinIO 相容儲存）存入，失敗退回本機，
 * 與一般上傳相同路徑；範例照已是壓縮過的公開照片，不再做 EXIF 處理。
 */
@Component
@ConditionalOnProperty(name = "app.demo-seed.enabled", havingValue = "true")
public class DemoSeedService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSeedService.class);

    static final String DEMO_USERNAME = "demo";
    /** 本機示範密碼（README 有寫）；只在 demo 種子開啟的本機環境存在。 */
    static final String DEMO_PASSWORD = "demo1234";

    private record DemoPost(String stationCode, String imageFile, String caption) {
    }

    private static final List<DemoPost> DEMO_POSTS = List.of(
            new DemoPost("R28", "tamsui.jpg", "淡水河邊的夕陽（範例照片）"),
            new DemoPost("R14", "yuanshan.jpg", "圓山大飯店夜景（範例照片）"),
            new DemoPost("R03", "taipei101.jpg", "台北101夜景（範例照片）"),
            new DemoPost("BL17", "sun-yat-sen-memorial-hall.jpg", "國父紀念館站旁的大巨蛋（範例照片）"));

    private final UserRepository userRepository;
    private final StationRepository stationRepository;
    private final PostRepository postRepository;
    private final PasswordEncoder passwordEncoder;
    private final PhotoStorage photoStorage;
    private final LocalPhotoStorage localPhotoStorage;
    private final String imageDir;

    public DemoSeedService(UserRepository userRepository,
                           StationRepository stationRepository,
                           PostRepository postRepository,
                           PasswordEncoder passwordEncoder,
                           PhotoStorage photoStorage,
                           LocalPhotoStorage localPhotoStorage,
                           @Value("${app.demo-seed.image-dir:}") String imageDir) {
        this.userRepository = userRepository;
        this.stationRepository = stationRepository;
        this.postRepository = postRepository;
        this.passwordEncoder = passwordEncoder;
        this.photoStorage = photoStorage;
        this.localPhotoStorage = localPhotoStorage;
        this.imageDir = imageDir == null ? "" : imageDir.trim();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Path dir = resolveImageDir();
        if (dir == null) {
            log.warn("Demo seed enabled but example images not found, skipping demo posts");
            return;
        }
        User demo = userRepository.findByUsername(DEMO_USERNAME).orElseGet(() ->
                userRepository.save(new User(DEMO_USERNAME, null,
                        passwordEncoder.encode(DEMO_PASSWORD), true)));
        for (DemoPost demoPost : DEMO_POSTS) {
            Station station = stationRepository.findByCode(demoPost.stationCode()).orElse(null);
            if (station == null) {
                log.warn("Demo seed: station {} not found, skipping", demoPost.stationCode());
                continue;
            }
            if (postRepository.countPhotosByUserAndStation(demo, station) > 0) {
                continue; // 已種過，冪等跳過
            }
            Path image = dir.resolve(demoPost.imageFile());
            if (!Files.exists(image)) {
                log.warn("Demo seed: image {} not found, skipping", image);
                continue;
            }
            try {
                byte[] bytes = Files.readAllBytes(image);
                String objectName = UUID.randomUUID() + ".jpg";
                String photoUrl = storeWithFallback(objectName, bytes);
                Post post = new Post(demo, station, demoPost.caption());
                post.addPhoto(objectName, photoUrl, photoUrl);
                postRepository.save(post);
                log.info("Demo seed: created {} post at {}", DEMO_USERNAME, station.getName());
            } catch (Exception e) {
                // 種子失敗不擋啟動（例如儲存暫時不可用），下次重啟會再試。
                log.warn("Demo seed: failed to create post at {}: {}", station.getName(), e.getMessage());
            }
        }
    }

    private String storeWithFallback(String objectName, byte[] bytes) throws Exception {
        try {
            return photoStorage.store(objectName, bytes, "image/jpeg");
        } catch (Exception e) {
            log.warn("Demo seed: primary storage failed, falling back to local: {}", e.getMessage());
            return localPhotoStorage.store(objectName, bytes, "image/jpeg");
        }
    }

    /** 範例照目錄：環境變數指定優先，其次 Docker 映像內的 /app/demo-images，再來 repo 相對路徑。 */
    private Path resolveImageDir() {
        List<Path> candidates = imageDir.isEmpty()
                ? List.of(Path.of("/app/demo-images"), Path.of("docs/images/examples"))
                : List.of(Path.of(imageDir), Path.of("/app/demo-images"), Path.of("docs/images/examples"));
        return candidates.stream().filter(Files::isDirectory).findFirst().orElse(null);
    }
}
