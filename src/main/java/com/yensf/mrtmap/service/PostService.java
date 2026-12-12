package com.yensf.mrtmap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.cache.CacheService;
import com.yensf.mrtmap.dto.Dtos.FeedResponse;
import com.yensf.mrtmap.dto.Dtos.LikeResponse;
import com.yensf.mrtmap.dto.Dtos.PostResponse;
import com.yensf.mrtmap.dto.Dtos.RatingResponse;
import com.yensf.mrtmap.dto.Dtos.RatingSummary;
import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.PostLike;
import com.yensf.mrtmap.model.Rating;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.PostLikeRepository;
import com.yensf.mrtmap.repository.PostRepository;
import com.yensf.mrtmap.repository.RatingRepository;
import com.yensf.mrtmap.repository.StationRepository;
import com.yensf.mrtmap.repository.UserRepository;
import com.yensf.mrtmap.storage.LocalPhotoStorage;
import com.yensf.mrtmap.storage.PhotoStorage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * 貼文上傳、評分與查詢。
 * 上傳規則：一篇貼文帶 1-2 張照片（第 6 步），只收 JPG/PNG/WebP、單檔上限 10MB（手機拍照為主要情境）、車站須存在、每人每站最多 2 張（照照片總數算）。
 * 手機大圖上傳後會壓縮（最長邊超過 1920px 才縮小，JPG/PNG；WebP 由 ImageIO 讀不到故跳過）
 * 並產生 400px 寬縮圖供動態牆使用；讀不到圖片時跳過壓縮與縮圖，不影響上傳。
 * 第 3 步：照片預設存 MinIO（S3 兼容），MinIO 寫入失敗時退回本機 uploads/；
 * 讚數、評分統計與動態牆分頁快取在 Redis，Redis 壞了直接查資料庫。
 */
@Service
public class PostService {

    public static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    public static final int MAX_PHOTOS_PER_USER_PER_STATION = 2;
    public static final int MAX_PHOTOS_PER_POST = 2;
    private static final int MAX_PHOTO_WIDTH = 1920;
    private static final int THUMBNAIL_WIDTH = 400;

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final PostRepository postRepository;
    private final PostLikeRepository likeRepository;
    private final RatingRepository ratingRepository;
    private final StationRepository stationRepository;
    private final UserRepository userRepository;
    private final PhotoStorage photoStorage;
    private final LocalPhotoStorage localPhotoStorage;
    private final CacheService cache;
    private final ObjectMapper objectMapper;

    public PostService(PostRepository postRepository,
                       PostLikeRepository likeRepository,
                       RatingRepository ratingRepository,
                       StationRepository stationRepository,
                       UserRepository userRepository,
                       PhotoStorage photoStorage,
                       LocalPhotoStorage localPhotoStorage,
                       CacheService cache,
                       ObjectMapper objectMapper) {
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.ratingRepository = ratingRepository;
        this.stationRepository = stationRepository;
        this.userRepository = userRepository;
        this.photoStorage = photoStorage;
        this.localPhotoStorage = localPhotoStorage;
        this.cache = cache;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PostResponse createPost(String username, long stationId, String caption, List<MultipartFile> photos) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        Station station = stationRepository.findById(stationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Station not found: " + stationId));

        if (photos == null || photos.isEmpty() || photos.stream().allMatch(MultipartFile::isEmpty)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo file is required");
        }
        if (photos.size() > MAX_PHOTOS_PER_POST) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A post can have at most " + MAX_PHOTOS_PER_POST + " photos");
        }
        // 先把每一張都驗證完（大小、格式），才開始存檔，避免存了一半才發現第二張不合格。
        for (MultipartFile photo : photos) {
            validatePhoto(photo);
        }
        // 每人每站最多 2 張，照照片總數算（一篇帶 2 張就用完額度）。
        if (postRepository.countPhotosByUserAndStation(user, station) + photos.size()
                > MAX_PHOTOS_PER_USER_PER_STATION) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Each user can upload at most 2 photos per station");
        }

        Post post = new Post(user, station, caption);
        for (MultipartFile photo : photos) {
            storePhoto(post, photo);
        }
        post = postRepository.save(post);
        cache.evictPattern("feed:");
        return toResponse(post);
    }

    /** 單張照片檢查：非空、單檔上限 10MB、只收 JPG/PNG/WebP。 */
    private static void validatePhoto(MultipartFile photo) {
        if (photo == null || photo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo file is required");
        }
        if (photo.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo must be at most 10MB");
        }
        String extension = extensionOf(photo.getOriginalFilename());
        String contentType = photo.getContentType();
        boolean typeOk = contentType != null && ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase());
        boolean extOk = extension != null && ALLOWED_EXTENSIONS.contains(extension);
        if (!typeOk && !extOk) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only JPG, PNG and WebP photos are allowed");
        }
    }

    /** 壓縮、產生縮圖、存檔，把一張照片掛到貼文上（順序照呼叫先後）。 */
    private void storePhoto(Post post, MultipartFile photo) {
        String extension = extensionOf(photo.getOriginalFilename());
        String contentType = photo.getContentType();
        byte[] bytes;
        try {
            bytes = photo.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read photo");
        }
        String format = extension == null ? "jpg" : (extension.equals("jpeg") ? "jpg" : extension);
        String contentTypeOrDefault = contentType != null ? contentType : "image/jpeg";

        // 壓縮原圖並產生縮圖；失敗（例如測試用的假圖片檔頭）時用原圖，不影響上傳。
        byte[] mainBytes = compress(bytes, MAX_PHOTO_WIDTH, format);
        byte[] thumbBytes = thumbnail(bytes, format);

        String storedName = java.util.UUID.randomUUID() + "." + format;
        String photoUrl = storeWithFallback(storedName, mainBytes, contentTypeOrDefault);
        String thumbnailUrl = null;
        if (thumbBytes != null) {
            String base = storedName.substring(0, storedName.lastIndexOf('.'));
            thumbnailUrl = storeWithFallback(base + "-thumb." + format, thumbBytes, contentTypeOrDefault);
        }
        post.addPhoto(storedName, photoUrl, thumbnailUrl);
    }

    /**
     * 存照片：先走主要儲存（預設 MinIO），失敗時退回本機 uploads/，兩個都失敗才回 500。
     */
    private String storeWithFallback(String objectName, byte[] bytes, String contentType) {
        try {
            return photoStorage.store(objectName, bytes, contentType);
        } catch (Exception e) {
            try {
                return localPhotoStorage.store(objectName, bytes, contentType);
            } catch (Exception fallbackFailure) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store photo");
            }
        }
    }

    /** 按讚：冪等，同一使用者重複按讚不重複計數；按讚後清掉該貼文的統計快取。 */
    @Transactional
    public LikeResponse likePost(String username, long postId) {
        Post post = getPostOr404(postId);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        if (!likeRepository.existsByPostAndUser(post, user)) {
            likeRepository.save(new PostLike(post, user));
            cache.invalidatePost(postId);
        }
        return new LikeResponse(post.getId(), true, likeCount(post));
    }

    /**
     * 評分：一人一張照片只能評一次，再評是改分數。分數須在 1-10 之間（DTO 已先驗證）。
     */
    @Transactional
    public RatingResponse ratePost(String username, long postId, int score) {
        if (score < 1 || score > 10) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score must be between 1 and 10");
        }
        Post post = getPostOr404(postId);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        Rating rating = ratingRepository.findByPostAndUser(post, user)
                .map(existing -> {
                    existing.setScore(score);
                    return existing;
                })
                .orElseGet(() -> new Rating(post, user, score));
        rating = ratingRepository.save(rating);
        cache.invalidatePost(postId);
        return RatingResponse.of(rating, averageRating(post), ratingCount(post));
    }

    @Transactional(readOnly = true)
    public RatingSummary ratingSummary(long postId) {
        Post post = getPostOr404(postId);
        return new RatingSummary(post.getId(), averageRating(post), ratingCount(post));
    }

    /** 平均分四捨五入到小數第 2 位；無人評分時回 null。先查 Redis 快取，miss 才查資料庫。 */
    @Transactional(readOnly = true)
    public Double averageRating(Post post) {
        String key = "post:" + post.getId() + ":ratingAvg";
        Double cached = cache.getDouble(key);
        if (cached != null) {
            return cached;
        }
        Double avg = ratingRepository.averageScoreByPost(post);
        Double rounded = avg == null ? null : Math.round(avg * 100.0) / 100.0;
        if (rounded != null) {
            cache.putDouble(key, rounded);
        }
        return rounded;
    }

    @Transactional(readOnly = true)
    public long likeCount(Post post) {
        String key = "post:" + post.getId() + ":likes";
        Long cached = cache.getLong(key);
        if (cached != null) {
            return cached;
        }
        long count = likeRepository.countByPost(post);
        cache.putLong(key, count);
        return count;
    }

    @Transactional(readOnly = true)
    public long ratingCount(Post post) {
        String key = "post:" + post.getId() + ":ratingCount";
        Long cached = cache.getLong(key);
        if (cached != null) {
            return cached;
        }
        long count = ratingRepository.countByPost(post);
        cache.putLong(key, count);
        return count;
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> feed(int page, int size) {
        String key = "feed:page:" + page + ":size:" + size;
        String cached = cache.get(key);
        if (cached != null) {
            try {
                FeedResponse feed = objectMapper.readValue(cached, FeedResponse.class);
                PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
                return new PageImpl<>(feed.content(), pageable, feed.totalElements());
            } catch (Exception ignored) {
                // 快取內容壞了就當作沒命中，繼續查資料庫。
            }
        }
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<PostResponse> result = postRepository.findAllByOrderByCreatedAtDescIdDesc(pageable).map(this::toResponse);
        try {
            FeedResponse feed = new FeedResponse(result.getContent(), result.getNumber(), result.getSize(),
                    result.getTotalElements(), result.getTotalPages());
            cache.put(key, objectMapper.writeValueAsString(feed));
        } catch (Exception ignored) {
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<PostResponse> postsByStation(long stationId) {
        if (!stationRepository.existsById(stationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Station not found: " + stationId);
        }
        return postRepository.findByStationIdOrderByCreatedAtDescIdDesc(stationId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Post getPostOr404(long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found: " + postId));
    }

    public PostResponse toResponse(Post post) {
        return PostResponse.of(post,
                likeCount(post),
                averageRating(post),
                ratingCount(post));
    }

    private static String extensionOf(String filename) {
        if (filename == null || !filename.contains(".")) {
            return null;
        }
        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        return ext.isBlank() ? null : ext;
    }

    /**
     * 壓縮：JPG/PNG 才處理（WebP 標準 ImageIO 讀不到，直接回原圖）。
     * 最長邊超過上限才縮小，否則回原圖；讀不到圖片時也回原圖，不影響上傳。
     */
    private static byte[] compress(byte[] bytes, int maxWidth, String format) {
        if (format.equals("webp")) {
            return bytes;
        }
        try {
            BufferedImage original = ImageIO.read(new ByteArrayInputStream(bytes));
            if (original == null || original.getWidth() <= maxWidth) {
                return bytes;
            }
            return writeImage(resize(original, maxWidth), format);
        } catch (Exception e) {
            return bytes;
        }
    }

    /** 縮圖 400px 寬；WebP 或讀不到圖片時回 null。 */
    private static byte[] thumbnail(byte[] bytes, String format) {
        if (format.equals("webp")) {
            return null;
        }
        try {
            BufferedImage original = ImageIO.read(new ByteArrayInputStream(bytes));
            if (original == null) {
                return null;
            }
            return writeImage(resize(original, THUMBNAIL_WIDTH), format);
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] writeImage(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    private static BufferedImage resize(BufferedImage original, int targetWidth) {
        int width = original.getWidth();
        int height = original.getHeight();
        if (width <= targetWidth) {
            return original;
        }
        int targetHeight = (int) Math.round((double) height * targetWidth / width);
        BufferedImage resized = new BufferedImage(targetWidth, targetHeight,
                original.getType() == BufferedImage.TYPE_CUSTOM ? BufferedImage.TYPE_INT_RGB : original.getType());
        Graphics2D g = resized.createGraphics();
        try {
            g.drawImage(original, 0, 0, targetWidth, targetHeight, null);
        } finally {
            g.dispose();
        }
        return resized;
    }
}
