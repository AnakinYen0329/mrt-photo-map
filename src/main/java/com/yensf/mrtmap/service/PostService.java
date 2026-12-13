package com.yensf.mrtmap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.cache.CacheService;
import com.yensf.mrtmap.dto.Dtos.FeedResponse;
import com.yensf.mrtmap.dto.Dtos.AdminReportResponse;
import com.yensf.mrtmap.dto.Dtos.LikeResponse;
import com.yensf.mrtmap.dto.Dtos.PostResponse;
import com.yensf.mrtmap.dto.Dtos.RatingResponse;
import com.yensf.mrtmap.dto.Dtos.RatingSummary;
import com.yensf.mrtmap.dto.Dtos.ReportResponse;
import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.PostLike;
import com.yensf.mrtmap.model.PostReport;
import com.yensf.mrtmap.model.Rating;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.PostLikeRepository;
import com.yensf.mrtmap.repository.PostReportRepository;
import com.yensf.mrtmap.repository.PostRepository;
import com.yensf.mrtmap.repository.RatingRepository;
import com.yensf.mrtmap.repository.StationRepository;
import com.yensf.mrtmap.repository.UserRepository;
import com.yensf.mrtmap.storage.LocalPhotoStorage;
import com.yensf.mrtmap.storage.PhotoStorage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * 貼文上傳、評分與查詢。
 * 上傳規則：一篇貼文帶 1 張照片，只收 JPG/PNG/WebP、單檔上限 10MB（手機拍照為主要情境）、車站須存在、每人每站最多 1 張。
 * 安全檢查（部署前強化）：格式以檔案內容 magic bytes 判定，不信任副檔名/Content-Type，
 * JPG/PNG 必須能實際解碼且像素數有上限（防假圖片與解壓縮炸彈）；存檔前重新編碼，
 * 去除 EXIF（含 GPS 定位）等 metadata，WebP 則移除 EXIF/XMP chunk。
 * 移除 EXIF 前先套用 EXIF Orientation（手機直式照片像素常為橫式、靠此標記轉正），
 * 否則直式照片重新編碼後會變橫式。
 * 手機大圖上傳後會壓縮（最長邊超過 1920px 才縮小）並產生 400px 寬縮圖供動態牆使用。
 * 第 3 步：照片預設存 MinIO（S3 兼容），MinIO 寫入失敗時退回本機 uploads/；
 * 讚數、評分統計與動態牆分頁快取在 Redis，Redis 壞了直接查資料庫。
 */
@Service
public class PostService {

    public static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    public static final int MAX_PHOTOS_PER_USER_PER_STATION = 1;
    public static final int MAX_PHOTOS_PER_POST = 1;
    private static final int MAX_PHOTO_WIDTH = 1920;
    private static final int THUMBNAIL_WIDTH = 400;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    /** 解碼後像素上限（防解壓縮炸彈：小檔案解出超大圖耗盡記憶體）。 */
    static final long MAX_PIXELS = 60_000_000L;
    static final int MAX_CAPTION_LENGTH = 500;
    static final int MAX_FEED_SIZE = 50;
    /** 檢舉達此人數（不同使用者）自動隱藏待管理員審核。 */
    public static final int REPORT_AUTO_HIDE_THRESHOLD = 3;

    private final PostRepository postRepository;
    private final PostLikeRepository likeRepository;
    private final RatingRepository ratingRepository;
    private final PostReportRepository reportRepository;
    private final StationRepository stationRepository;
    private final UserRepository userRepository;
    private final PhotoStorage photoStorage;
    private final LocalPhotoStorage localPhotoStorage;
    private final CacheService cache;
    private final ObjectMapper objectMapper;

    public PostService(PostRepository postRepository,
                       PostLikeRepository likeRepository,
                       RatingRepository ratingRepository,
                       PostReportRepository reportRepository,
                       StationRepository stationRepository,
                       UserRepository userRepository,
                       PhotoStorage photoStorage,
                       LocalPhotoStorage localPhotoStorage,
                       CacheService cache,
                       ObjectMapper objectMapper) {
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.ratingRepository = ratingRepository;
        this.reportRepository = reportRepository;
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
        String cleanCaption = validateCaption(caption);
        // 先把每一張都驗證完（大小、內容格式、解碼），才開始存檔，避免存了一半才發現第二張不合格。
        List<ValidatedPhoto> validated = photos.stream().map(PostService::validatePhoto).toList();
        // 每人每站最多 1 張，照照片總數算。
        if (postRepository.countPhotosByUserAndStation(user, station) + photos.size()
                > MAX_PHOTOS_PER_USER_PER_STATION) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Each user can upload at most " + MAX_PHOTOS_PER_USER_PER_STATION + " photo per station");
        }

        Post post = new Post(user, station, cleanCaption);
        for (ValidatedPhoto photo : validated) {
            storePhoto(post, photo);
        }
        post = postRepository.save(post);
        cache.evictPattern("feed:");
        return toResponse(post, username);
    }

    /** caption 長度上限 500 字；空白視為未填。顯示端由 React 跳脫，不做 HTML 過濾。 */
    private static String validateCaption(String caption) {
        if (caption == null || caption.isBlank()) {
            return null;
        }
        String trimmed = caption.trim();
        if (trimmed.length() > MAX_CAPTION_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Caption must be at most " + MAX_CAPTION_LENGTH + " characters");
        }
        return trimmed;
    }

    /** 已驗證的照片：格式由內容判定，image 為解碼結果（WebP 為 null，ImageIO 不支援）。 */
    record ValidatedPhoto(byte[] bytes, String format, String contentType, BufferedImage image) {
    }

    /**
     * 單張照片檢查：非空、單檔上限 10MB、內容必須真的是 JPG/PNG/WebP。
     * 格式看 magic bytes，不信任副檔名與 Content-Type（兩者與內容不符時拒絕），
     * 避免把 HTML/腳本改名成 .jpg 上傳後被公開儲存以錯誤型別提供。
     */
    private static ValidatedPhoto validatePhoto(MultipartFile photo) {
        if (photo == null || photo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo file is required");
        }
        if (photo.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo must be at most 10MB");
        }
        byte[] bytes;
        try {
            bytes = photo.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read photo");
        }
        String format = sniffFormat(bytes);
        if (format == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only JPG, PNG and WebP photos are allowed");
        }
        String extension = extensionOf(photo.getOriginalFilename());
        if (extension != null && ALLOWED_EXTENSIONS.contains(extension)
                && !extensionMatchesFormat(extension, format)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Photo content does not match its file extension");
        }
        String contentType = switch (format) {
            case "jpg" -> "image/jpeg";
            case "png" -> "image/png";
            default -> "image/webp";
        };
        String declared = photo.getContentType();
        if (declared != null && !declared.isBlank()
                && !declared.equalsIgnoreCase(contentType)
                && !declared.equalsIgnoreCase("application/octet-stream")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Photo content does not match its content type");
        }
        BufferedImage image = format.equals("webp") ? null : decodeChecked(bytes);
        if (image != null) {
            // 先依 EXIF Orientation 轉正像素，之後重新編碼移除 EXIF 才不會把直式照片變橫式。
            // WebP 不經 ImageIO 解碼、無法旋轉像素，僅移除 EXIF chunk（手機 WebP 罕見帶 orientation）。
            image = applyOrientation(image, readExifOrientation(bytes, format));
        }
        return new ValidatedPhoto(bytes, format, contentType, image);
    }

    private static boolean extensionMatchesFormat(String extension, String format) {
        return extension.equals(format) || (extension.equals("jpeg") && format.equals("jpg"));
    }

    /** 以 magic bytes 判定格式：JPEG FF D8 FF、PNG 89 50 4E 47、WebP RIFF....WEBP。 */
    static String sniffFormat(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && (bytes[4] & 0xFF) == 0x0D && (bytes[5] & 0xFF) == 0x0A
                && (bytes[6] & 0xFF) == 0x1A && (bytes[7] & 0xFF) == 0x0A) {
            return "png";
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "webp";
        }
        return null;
    }

    /** 先讀尺寸檢查像素上限，再實際解碼；解不出來（假圖片）回 400。 */
    private static BufferedImage decodeChecked(byte[] bytes) {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw badPhoto();
            }
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw badPhoto();
            }
            var reader = readers.next();
            try {
                reader.setInput(input);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > MAX_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo dimensions are too large");
                }
                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw badPhoto();
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw badPhoto();
        }
    }

    private static ResponseStatusException badPhoto() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo file is not a valid image");
    }

    /**
     * 重新編碼後存檔：JPG/PNG 一律重新編碼（去除 EXIF/GPS 等 metadata，順便縮小大圖），
     * WebP 移除 EXIF/XMP chunk。檔名由伺服器產生 UUID，不使用原始檔名。
     */
    private void storePhoto(Post post, ValidatedPhoto photo) {
        byte[] mainBytes;
        byte[] thumbBytes = null;
        if (photo.format().equals("webp")) {
            mainBytes = stripWebpMetadata(photo.bytes());
        } else {
            try {
                BufferedImage image = photo.image();
                // 以最長邊為準縮小（轉正後直式照片高>寬，只看寬度會漏縮）。
                BufferedImage main = Math.max(image.getWidth(), image.getHeight()) > MAX_PHOTO_WIDTH
                        ? resizeToLongestEdge(image, MAX_PHOTO_WIDTH) : image;
                mainBytes = writeImage(main, photo.format());
                thumbBytes = writeImage(resize(image, THUMBNAIL_WIDTH), photo.format());
            } catch (IOException e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to process photo");
            }
        }
        String storedName = java.util.UUID.randomUUID() + "." + photo.format();
        String photoUrl = storeWithFallback(storedName, mainBytes, photo.contentType());
        String thumbnailUrl = null;
        if (thumbBytes != null) {
            String base = storedName.substring(0, storedName.lastIndexOf('.'));
            thumbnailUrl = storeWithFallback(base + "-thumb." + photo.format(), thumbBytes, photo.contentType());
        }
        post.addPhoto(storedName, photoUrl, thumbnailUrl);
    }

    /** 移除 WebP 的 EXIF / XMP chunk（可能含 GPS 定位），並清掉 VP8X 對應旗標。 */
    public static byte[] stripWebpMetadata(byte[] bytes) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(bytes, 0, 12); // RIFF + size（稍後修正）+ WEBP
            int offset = 12;
            while (offset + 8 <= bytes.length) {
                String type = new String(bytes, offset, 4, java.nio.charset.StandardCharsets.US_ASCII);
                long chunkSize = (bytes[offset + 4] & 0xFFL)
                        | ((bytes[offset + 5] & 0xFFL) << 8)
                        | ((bytes[offset + 6] & 0xFFL) << 16)
                        | ((bytes[offset + 7] & 0xFFL) << 24);
                int total = (int) (8 + chunkSize + (chunkSize % 2));
                if (offset + total > bytes.length) {
                    return bytes; // 結構異常就不動原檔，避免存出損壞檔案
                }
                if (!type.equals("EXIF") && !type.equals("XMP ")) {
                    byte[] chunk = java.util.Arrays.copyOfRange(bytes, offset, offset + total);
                    if (type.equals("VP8X") && chunk.length > 8) {
                        chunk[8] &= ~(0x08 | 0x04); // 清除 EXIF / XMP 旗標
                    }
                    out.write(chunk);
                }
                offset += total;
            }
            byte[] result = out.toByteArray();
            int riffSize = result.length - 8;
            result[4] = (byte) riffSize;
            result[5] = (byte) (riffSize >> 8);
            result[6] = (byte) (riffSize >> 16);
            result[7] = (byte) (riffSize >> 24);
            return result;
        } catch (Exception e) {
            return bytes;
        }
    }

    /**
     * 存照片：先走主要儲存（預設 MinIO），失敗時退回本機 uploads/，兩個都失敗才回 500。
     */
    private String storeWithFallback(String objectName, byte[] bytes, String contentType) {
        try {
            return photoStorage.store(objectName, bytes, contentType);
        } catch (Exception e) {
            // 退回本機前一定要留 log，不然正式環境照片存去哪了查不到（本機是暫存、重啟就消失）。
            System.err.println("primary storage failed, falling back to local: " + e);
            try {
                return localPhotoStorage.store(objectName, bytes, contentType);
            } catch (Exception fallbackFailure) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store photo");
            }
        }
    }

    /**
     * 按讚 toggle（階段二）：沒按過就按讚、按過再按一次取消。
     * 隱藏貼文視為不存在（404），避免繞過審核互動。
     */
    @Transactional
    public LikeResponse likePost(String username, long postId) {
        Post post = getVisiblePostOr404(postId);
        User user = requireUser(username);
        var existing = likeRepository.findByPostAndUser(post, user);
        boolean liked;
        if (existing.isPresent()) {
            likeRepository.delete(existing.get());
            liked = false;
        } else {
            likeRepository.save(new PostLike(post, user));
            liked = true;
        }
        cache.invalidatePost(postId);
        cache.evictPattern("feed:");
        return new LikeResponse(post.getId(), liked, likeCount(post));
    }

    /** 取消按讚（冪等：本來沒按也回 liked=false）。 */
    @Transactional
    public LikeResponse unlikePost(String username, long postId) {
        Post post = getVisiblePostOr404(postId);
        User user = requireUser(username);
        likeRepository.findByPostAndUser(post, user).ifPresent(likeRepository::delete);
        cache.invalidatePost(postId);
        cache.evictPattern("feed:");
        return new LikeResponse(post.getId(), false, likeCount(post));
    }

    /** 編輯自己的貼文說明（限作者，別人 403；caption 空白視為清空）。 */
    @Transactional
    public PostResponse updateCaption(String username, long postId, String caption) {
        Post post = getPostOr404(postId);
        requireAuthor(username, post);
        post.setCaption(validateCaption(caption));
        post = postRepository.save(post);
        cache.evictPattern("feed:");
        return toResponse(post, username);
    }

    /**
     * 刪除自己的貼文（限作者，別人 403）：連同評分、按讚、檢舉紀錄與
     * 照片物件（主圖+縮圖，主要儲存與本機備援都試刪）一起移除。
     * 物件刪除 best-effort：失敗只 log，不擋貼文刪除（避免 R2 暫時故障就刪不掉貼文），
     * 代價是可能留孤兒物件，log 有檔名可事後清理。
     */
    @Transactional
    public void deletePost(String username, long postId) {
        Post post = getPostOr404(postId);
        requireAuthor(username, post);
        java.util.List<String> objectNames = new java.util.ArrayList<>();
        post.getPhotos().forEach(photo -> {
            objectNames.add(photo.getPhotoPath());
            String path = photo.getPhotoPath();
            int dot = path.lastIndexOf('.');
            if (dot > 0) {
                objectNames.add(path.substring(0, dot) + "-thumb" + path.substring(dot));
            }
        });
        ratingRepository.deleteByPost(post);
        likeRepository.deleteByPost(post);
        reportRepository.deleteByPost(post);
        postRepository.delete(post);
        for (String objectName : objectNames) {
            deleteObjectQuietly(objectName);
        }
        cache.invalidatePost(postId);
        cache.evictPattern("feed:");
    }

    private void deleteObjectQuietly(String objectName) {
        try {
            photoStorage.delete(objectName);
        } catch (Exception e) {
            System.err.println("failed to delete photo object " + objectName + ": " + e.getMessage());
        }
        // 照片可能當初退回本機備援，兩邊都試刪（本機刪除冪等）。
        if (photoStorage != localPhotoStorage) {
            try {
                localPhotoStorage.delete(objectName);
            } catch (Exception e) {
                System.err.println("failed to delete local photo " + objectName + ": " + e.getMessage());
            }
        }
    }

    /**
     * 檢舉貼文：同一人同貼文只能一次（重複 409）、不能檢舉自己的（400）、
     * 隱藏貼文視為不存在（404）。不同使用者檢舉達門檻自動隱藏待審。
     */
    @Transactional
    public ReportResponse reportPost(String username, long postId, String reason, String details) {
        Post post = getVisiblePostOr404(postId);
        User user = requireUser(username);
        if (post.getUser().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot report your own post");
        }
        if (reportRepository.existsByPostAndReporter(post, user)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already reported this post");
        }
        String cleanDetails = details == null || details.isBlank() ? null : details.trim();
        reportRepository.save(new PostReport(post, user, reason, cleanDetails));
        long count = reportRepository.countByPost(post);
        if (count >= REPORT_AUTO_HIDE_THRESHOLD && !post.isHidden()) {
            post.setHidden(true);
            postRepository.save(post);
            cache.evictPattern("feed:");
        }
        return new ReportResponse(post.getId(), count, post.isHidden());
    }

    /** 管理員審核清單：全部檢舉最新在前（含貼文摘要與目前狀態）。 */
    @Transactional(readOnly = true)
    public java.util.List<AdminReportResponse> adminReports() {
        return reportRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(r -> {
                    Post post = r.getPost();
                    String photoUrl = post.getPhotos().isEmpty() ? null
                            : post.getPhotos().get(0).getThumbnailUrl() != null
                            ? post.getPhotos().get(0).getThumbnailUrl()
                            : post.getPhotos().get(0).getPhotoUrl();
                    return new AdminReportResponse(r.getId(), post.getId(),
                            post.getUser().getUsername(), post.getStation().getName(),
                            post.getCaption(), photoUrl, r.getReporter().getUsername(),
                            r.getReason(), r.getDetails(), r.getStatus(),
                            reportRepository.countByPost(post), post.isHidden(), r.getCreatedAt());
                }).toList();
    }

    /** 管理員下架貼文：隱藏並把該貼文待審檢舉標記已處理。 */
    @Transactional
    public PostResponse adminHidePost(long postId) {
        Post post = getPostOr404(postId);
        post.setHidden(true);
        postRepository.save(post);
        reportRepository.findByPost(post).forEach(r -> {
            if (PostReport.STATUS_PENDING.equals(r.getStatus())) {
                r.setStatus(PostReport.STATUS_ACTIONED);
                reportRepository.save(r);
            }
        });
        cache.evictPattern("feed:");
        return toResponse(post, null);
    }

    /** 管理員恢復貼文：取消隱藏並駁回該貼文待審檢舉（之後再被檢舉重新計門檻）。 */
    @Transactional
    public PostResponse adminRestorePost(long postId) {
        Post post = getPostOr404(postId);
        post.setHidden(false);
        postRepository.save(post);
        reportRepository.findByPost(post).forEach(r -> {
            if (PostReport.STATUS_PENDING.equals(r.getStatus())) {
                r.setStatus(PostReport.STATUS_DISMISSED);
                reportRepository.save(r);
            }
        });
        cache.evictPattern("feed:");
        return toResponse(post, null);
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private void requireAuthor(String username, Post post) {
        if (!post.getUser().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the author can modify this post");
        }
    }

    /** 公開互動用：隱藏貼文一律 404，不洩漏審核狀態給一般使用者。 */
    private Post getVisiblePostOr404(long postId) {
        Post post = getPostOr404(postId);
        if (post.isHidden()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found: " + postId);
        }
        return post;
    }

    /**
     * 評分：一人一張照片只能評一次，再評是改分數。分數須在 1-10 之間（DTO 已先驗證）。
     */
    @Transactional
    public RatingResponse ratePost(String username, long postId, int score) {
        if (score < 1 || score > 10) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score must be between 1 and 10");
        }
        Post post = getVisiblePostOr404(postId);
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
        cache.evictPattern("feed:");
        return RatingResponse.of(rating, averageRating(post), ratingCount(post));
    }

    @Transactional(readOnly = true)
    public RatingSummary ratingSummary(long postId) {
        Post post = getVisiblePostOr404(postId);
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

    /**
     * 動態牆：sort=latest（最新，預設）/ top（最高分）/ likes（最多讚），
     * 一律排除審核隱藏貼文。viewerUsername 可為 null（未登入），
     * 回應含該登入者的 likedByMe / myScore，所以快取 key 帶 viewer 區分。
     */
    @Transactional(readOnly = true)
    public Page<PostResponse> feed(int page, int size, String sort, String viewerUsername) {
        if (page < 0 || size < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page or size");
        }
        String normalizedSort = sort == null || sort.isBlank() ? "latest" : sort.trim().toLowerCase();
        if (!java.util.Set.of("latest", "top", "likes").contains(normalizedSort)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "sort must be latest, top or likes");
        }
        size = Math.min(size, MAX_FEED_SIZE);
        String key = "feed:sort:" + normalizedSort + ":page:" + page + ":size:" + size
                + ":viewer:" + (viewerUsername == null ? "anon" : viewerUsername);
        String cached = cache.get(key);
        if (cached != null) {
            try {
                FeedResponse feed = objectMapper.readValue(cached, FeedResponse.class);
                PageRequest pageable = PageRequest.of(page, size);
                return new PageImpl<>(feed.content(), pageable, feed.totalElements());
            } catch (Exception ignored) {
                // 快取內容壞了就當作沒命中，繼續查資料庫。
            }
        }
        PageRequest pageable = PageRequest.of(page, size);
        Page<Post> posts = switch (normalizedSort) {
            case "top" -> postRepository.findVisibleOrderByAverageRatingDesc(pageable);
            case "likes" -> postRepository.findVisibleOrderByLikeCountDesc(pageable);
            default -> postRepository.findByHiddenFalseOrderByCreatedAtDescIdDesc(pageable);
        };
        Page<PostResponse> result = posts.map(post -> toResponse(post, viewerUsername));
        try {
            FeedResponse feed = new FeedResponse(result.getContent(), result.getNumber(), result.getSize(),
                    result.getTotalElements(), result.getTotalPages());
            cache.put(key, objectMapper.writeValueAsString(feed));
        } catch (Exception ignored) {
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<PostResponse> postsByStation(long stationId, String viewerUsername) {
        if (!stationRepository.existsById(stationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Station not found: " + stationId);
        }
        return postRepository.findByStationIdAndHiddenFalseOrderByCreatedAtDescIdDesc(stationId)
                .stream().map(post -> toResponse(post, viewerUsername)).toList();
    }

    @Transactional(readOnly = true)
    public Post getPostOr404(long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found: " + postId));
    }

    public PostResponse toResponse(Post post, String viewerUsername) {
        boolean likedByMe = false;
        Integer myScore = null;
        if (viewerUsername != null) {
            var viewer = userRepository.findByUsername(viewerUsername);
            if (viewer.isPresent()) {
                likedByMe = likeRepository.existsByPostAndUser(post, viewer.get());
                myScore = ratingRepository.findByPostAndUser(post, viewer.get())
                        .map(Rating::getScore).orElse(null);
            }
        }
        return PostResponse.of(post,
                likeCount(post),
                averageRating(post),
                ratingCount(post),
                likedByMe,
                myScore);
    }

    private static String extensionOf(String filename) {
        if (filename == null || !filename.contains(".")) {
            return null;
        }
        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        return ext.isBlank() ? null : ext;
    }

    private static byte[] writeImage(BufferedImage image, String format) throws IOException {
        BufferedImage toWrite = image;
        if (format.equals("jpg") && image.getColorModel().hasAlpha()) {
            // JPEG 不支援透明度，先轉 RGB（白底）再寫，否則 ImageIO 會寫出空檔。
            toWrite = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = toWrite.createGraphics();
            try {
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, image.getWidth(), image.getHeight());
                g.drawImage(image, 0, 0, null);
            } finally {
                g.dispose();
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(toWrite, format, out)) {
            throw new IOException("No ImageIO writer for format " + format);
        }
        return out.toByteArray();
    }

    /**
     * 讀 EXIF Orientation（1-8），讀不到或格式異常回 1（不轉）。
     * JPG：APP1 "Exif\0\0" 後的 TIFF；PNG：eXIf chunk 內容即 TIFF。
     * 只解析 IFD0 的 Orientation tag（0x0112），不引入額外函式庫。
     */
    static int readExifOrientation(byte[] bytes, String format) {
        try {
            byte[] tiff = switch (format) {
                case "jpg" -> jpegExifTiff(bytes);
                case "png" -> pngExifTiff(bytes);
                default -> null;
            };
            return tiff == null ? 1 : orientationFromTiff(tiff);
        } catch (Exception e) {
            return 1;
        }
    }

    private static byte[] jpegExifTiff(byte[] bytes) {
        int offset = 2; // 跳過 SOI (FF D8)
        while (offset + 4 <= bytes.length) {
            if ((bytes[offset] & 0xFF) != 0xFF) {
                return null;
            }
            int marker = bytes[offset + 1] & 0xFF;
            if (marker == 0xDA || marker == 0xD9) {
                return null; // SOS / EOI 之後不再有 metadata
            }
            int length = ((bytes[offset + 2] & 0xFF) << 8) | (bytes[offset + 3] & 0xFF);
            if (length < 2 || offset + 2 + length > bytes.length) {
                return null;
            }
            if (marker == 0xE1 && length >= 8
                    && bytes[offset + 4] == 'E' && bytes[offset + 5] == 'x'
                    && bytes[offset + 6] == 'i' && bytes[offset + 7] == 'f'
                    && bytes[offset + 8] == 0 && bytes[offset + 9] == 0) {
                return java.util.Arrays.copyOfRange(bytes, offset + 10, offset + 2 + length);
            }
            offset += 2 + length;
        }
        return null;
    }

    private static byte[] pngExifTiff(byte[] bytes) {
        int offset = 8; // 跳過 PNG signature
        while (offset + 8 <= bytes.length) {
            long chunkLength = ((bytes[offset] & 0xFFL) << 24) | ((bytes[offset + 1] & 0xFFL) << 16)
                    | ((bytes[offset + 2] & 0xFFL) << 8) | (bytes[offset + 3] & 0xFFL);
            String type = new String(bytes, offset + 4, 4, java.nio.charset.StandardCharsets.US_ASCII);
            if (chunkLength < 0 || offset + 8 + chunkLength > bytes.length) {
                return null;
            }
            if (type.equals("eXIf")) {
                return java.util.Arrays.copyOfRange(bytes, offset + 8, (int) (offset + 8 + chunkLength));
            }
            if (type.equals("IEND")) {
                return null;
            }
            offset += 8 + chunkLength + 4; // data + CRC
        }
        return null;
    }

    private static int orientationFromTiff(byte[] tiff) {
        if (tiff.length < 8) {
            return 1;
        }
        boolean littleEndian;
        if (tiff[0] == 'I' && tiff[1] == 'I') {
            littleEndian = true;
        } else if (tiff[0] == 'M' && tiff[1] == 'M') {
            littleEndian = false;
        } else {
            return 1;
        }
        if (u16(tiff, 2, littleEndian) != 42) {
            return 1;
        }
        long ifdOffset = u32(tiff, 4, littleEndian);
        if (ifdOffset + 2 > tiff.length) {
            return 1;
        }
        int entries = u16(tiff, (int) ifdOffset, littleEndian);
        for (int i = 0; i < entries; i++) {
            int entry = (int) ifdOffset + 2 + i * 12;
            if (entry + 12 > tiff.length) {
                return 1;
            }
            int tag = u16(tiff, entry, littleEndian);
            int type = u16(tiff, entry + 2, littleEndian);
            long count = u32(tiff, entry + 4, littleEndian);
            if (tag == 0x0112 && type == 3 && count >= 1) { // Orientation, SHORT
                int value = u16(tiff, entry + 8, littleEndian);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }

    private static int u16(byte[] b, int offset, boolean littleEndian) {
        return littleEndian
                ? (b[offset] & 0xFF) | ((b[offset + 1] & 0xFF) << 8)
                : ((b[offset] & 0xFF) << 8) | (b[offset + 1] & 0xFF);
    }

    private static long u32(byte[] b, int offset, boolean littleEndian) {
        return littleEndian
                ? (b[offset] & 0xFFL) | ((b[offset + 1] & 0xFFL) << 8)
                        | ((b[offset + 2] & 0xFFL) << 16) | ((b[offset + 3] & 0xFFL) << 24)
                : ((b[offset] & 0xFFL) << 24) | ((b[offset + 1] & 0xFFL) << 16)
                        | ((b[offset + 2] & 0xFFL) << 8) | (b[offset + 3] & 0xFFL);
    }

    /**
     * 依 EXIF Orientation 1-8 旋轉/翻轉像素。5-8 寬高互換
     * （例如手機直拍常見 Orientation=6：像素橫式、順時針轉 90 度後變直式）。
     */
    static BufferedImage applyOrientation(BufferedImage image, int orientation) {
        if (orientation <= 1 || orientation > 8) {
            return image;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        boolean swap = orientation >= 5;
        AffineTransform transform = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);       // 水平翻轉
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);      // 轉 180 度
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);       // 垂直翻轉
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);        // 轉置
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);       // 順時針 90 度
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);      // 反轉置
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);       // 逆時針 90 度
            default -> new AffineTransform();
        };
        BufferedImage result = new BufferedImage(swap ? h : w, swap ? w : h,
                image.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        try {
            g.drawImage(image, transform, null);
        } finally {
            g.dispose();
        }
        return result;
    }

    private static BufferedImage resizeToLongestEdge(BufferedImage original, int maxEdge) {
        int longest = Math.max(original.getWidth(), original.getHeight());
        if (longest <= maxEdge) {
            return original;
        }
        double scale = (double) maxEdge / longest;
        int targetWidth = Math.max(1, (int) Math.round(original.getWidth() * scale));
        int targetHeight = Math.max(1, (int) Math.round(original.getHeight() * scale));
        BufferedImage resized = new BufferedImage(targetWidth, targetHeight,
                original.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resized.createGraphics();
        try {
            g.drawImage(original, 0, 0, targetWidth, targetHeight, null);
        } finally {
            g.dispose();
        }
        return resized;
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
