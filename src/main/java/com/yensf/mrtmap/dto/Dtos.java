package com.yensf.mrtmap.dto;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.Rating;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.model.StationFollow;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public class Dtos {

    /**
     * 註冊。email 是否必填由寄信模式決定（強制驗證時必填，AuthService 檢查），
     * 所以這裡只驗格式不驗必填；舊版只帶 username/password 的請求在非強制模式仍相容。
     */
    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 30, message = "username must be 3-30 characters")
            @Pattern(regexp = "^[^\\s\\p{C}]+$", message = "username must not contain whitespace or control characters")
            String username,
            @Email(message = "email must be a valid email address")
            @Size(max = 254, message = "email must be at most 254 characters") String email,
            // 上限 72：BCrypt 只處理前 72 bytes，超過的部分等於沒設，明確擋下避免誤解。
            @NotBlank @Size(min = 8, max = 72, message = "password must be 8-72 characters") String password) {

        public RegisterRequest {
            // 前端未填 email 時可能送空字串，視同未填（不要被 @Email 擋下）；有填先 trim。
            if (email != null) {
                email = email.isBlank() ? null : email.trim();
            }
        }
    }

    /** 登入。username 欄位可填帳號或 email；密碼錯誤一律 401，不在格式驗證先擋。 */
    public record LoginRequest(
            @NotBlank @Size(max = 254, message = "username must be at most 254 characters") String username,
            @NotBlank @Size(max = 72, message = "password must be at most 72 characters") String password) {
    }

    /** 登入 / refresh 成功回應：access token（30 分鐘）+ refresh token（7 天，輪替）。 */
    public record AuthResponse(String token, String refreshToken, String username,
                               String email, boolean emailVerified) {
    }

    /** 註冊 / 綁定 email 回應。 */
    public record UserResponse(Long id, String username, String email, boolean emailVerified) {
    }

    /** GET /api/auth/me 回應。admin 表示是否為 ADMIN_USERNAME 指定的管理員（前端顯示審核頁用）。 */
    public record MeResponse(Long id, String username, String email, boolean emailVerified,
                             Instant createdAt, boolean admin) {
    }

    /** refresh / logout 請求。token 空白時 refresh 回 401、logout 冪等回 204。 */
    public record RefreshTokenRequest(@Size(max = 512, message = "refreshToken is too long") String refreshToken) {
    }

    /** email 驗證請求（連結 ?verifyToken= 帶入的原始 token）。 */
    public record VerifyEmailRequest(@NotBlank @Size(max = 512, message = "token is too long") String token) {
    }

    public record VerifyEmailResponse(String username, boolean emailVerified) {
    }

    /** 綁定 / 更換 email 請求（需登入）。 */
    public record BindEmailRequest(
            @NotBlank @Email(message = "email must be a valid email address")
            @Size(max = 254, message = "email must be at most 254 characters") String email) {

        public BindEmailRequest {
            if (email != null) {
                email = email.trim();
            }
        }
    }

    /**
     * 忘記密碼請求。永遠回 generic 訊息防帳號列舉，格式不對也一樣，
     * 所以刻意不加 @Email / @NotBlank 驗證。
     */
    public record ForgotPasswordRequest(String email) {
    }

    /** 密碼重設請求（連結 ?resetToken= 帶入的原始 token + 新密碼）。 */
    public record ResetPasswordRequest(
            @NotBlank @Size(max = 512, message = "token is too long") String token,
            @NotBlank @Size(min = 8, max = 72, message = "password must be 8-72 characters") String newPassword) {
    }

    /**
     * 改密碼請求（需登入）。refreshToken 可選：傳入目前裝置的 refresh token 時保留它，
     * 其他裝置的 refresh token 全部撤銷。
     */
    public record ChangePasswordRequest(
            @NotBlank @Size(max = 72, message = "password must be at most 72 characters") String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "password must be 8-72 characters") String newPassword,
            @Size(max = 512, message = "refreshToken is too long") String refreshToken) {
    }

    /** 通用訊息回應（重寄驗證、忘記密碼、重設/改密碼）。 */
    public record MessageResponse(String message) {
    }

    /** 貼文裡的一張照片。 */
    public record PhotoResponse(String photoUrl, String thumbnailUrl) {
    }

    public record PostResponse(
            Long id,
            String username,
            Long stationId,
            String stationName,
            String caption,
            // 相容舊版前端：photoUrl / thumbnailUrl 固定是第一張照片；完整清單看 photos。
            String photoUrl,
            String thumbnailUrl,
            java.util.List<PhotoResponse> photos,
            long likeCount,
            Double averageRating,
            long ratingCount,
            Instant createdAt,
            // 階段二：是否被審核隱藏（公開清單不會出現，作者個人頁/管理頁看得到）、
            // 目前登入者是否已按讚與給過的分數（未登入 likedByMe=false、myScore=null）。
            boolean hidden,
            boolean likedByMe,
            Integer myScore) {

        public static PostResponse of(Post post, long likeCount, Double averageRating, long ratingCount,
                                      boolean likedByMe, Integer myScore) {
            java.util.List<PhotoResponse> photos = post.getPhotos().stream()
                    .map(p -> new PhotoResponse(p.getPhotoUrl(), p.getThumbnailUrl()))
                    .toList();
            PhotoResponse first = photos.isEmpty() ? new PhotoResponse(null, null) : photos.get(0);
            return new PostResponse(
                    post.getId(),
                    post.getUser().getUsername(),
                    post.getStation().getId(),
                    post.getStation().getName(),
                    post.getCaption(),
                    first.photoUrl(),
                    first.thumbnailUrl(),
                    photos,
                    likeCount,
                    averageRating,
                    ratingCount,
                    post.getCreatedAt(),
                    post.isHidden(),
                    likedByMe,
                    myScore);
        }
    }

    /** 編輯貼文說明（限作者）：caption 可為 null/空白（清空），上限 500 字。 */
    public record UpdateCaptionRequest(
            @Size(max = 500, message = "caption must be at most 500 characters") String caption) {
    }

    /** 檢舉貼文：reason 為 SPAM / INAPPROPRIATE / COPYRIGHT / OTHER，details 可選。 */
    public record ReportRequest(
            @NotBlank @Pattern(regexp = "SPAM|INAPPROPRIATE|COPYRIGHT|OTHER",
                    message = "reason must be SPAM, INAPPROPRIATE, COPYRIGHT or OTHER") String reason,
            @Size(max = 500, message = "details must be at most 500 characters") String details) {
    }

    /** 檢舉回應：目前檢舉總數與貼文是否已被自動隱藏。 */
    public record ReportResponse(Long postId, long reportCount, boolean hidden) {
    }

    /** 管理員審核清單的一筆檢舉（含貼文摘要，管理員不用再查一次）。 */
    public record AdminReportResponse(
            Long reportId,
            Long postId,
            String authorUsername,
            String stationName,
            String caption,
            String photoUrl,
            String reporterUsername,
            String reason,
            String details,
            String status,
            long reportCount,
            boolean postHidden,
            Instant createdAt) {
    }

    public record LikeResponse(Long postId, boolean liked, long likeCount) {
    }

    public record FeedResponse(
            java.util.List<PostResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    /** 照片評分 1-10 分，超出範圍由 Bean Validation 擋下，回 400。 */
    public record RateRequest(@Min(value = 1, message = "score must be between 1 and 10")
                              @Max(value = 10, message = "score must be between 1 and 10") int score) {
    }

    public record RatingResponse(Long postId, String username, int score, Double averageRating, long ratingCount) {

        public static RatingResponse of(Rating rating, Double averageRating, long ratingCount) {
            return new RatingResponse(
                    rating.getPost().getId(),
                    rating.getUser().getUsername(),
                    rating.getScore(),
                    averageRating,
                    ratingCount);
        }
    }

    /** 追蹤車站狀態（追蹤／取消追蹤回應）。 */
    public record StationFollowResponse(Long stationId, String stationName, String code, String line,
                                        boolean following) {
        public static StationFollowResponse of(Station station, boolean following) {
            return new StationFollowResponse(station.getId(), station.getName(), station.getCode(),
                    station.getLine(), following);
        }
    }

    /** 已追蹤的車站（個人頁與追蹤清單用）。 */
    public record FollowedStationResponse(Long stationId, String stationName, String code, String line,
                                          Instant followedAt) {
        public static FollowedStationResponse of(StationFollow follow) {
            Station station = follow.getStation();
            return new FollowedStationResponse(station.getId(), station.getName(), station.getCode(),
                    station.getLine(), follow.getCreatedAt());
        }
    }

    /**
     * 個人頁：只含登入者自己的貼文、追蹤的車站、追蹤車站的最新貼文。
     * 不含其他使用者的非公開資料（貼文本身是公開的，上傳者帳號照常顯示）。
     */
    public record ProfileResponse(String username,
                                  java.util.List<PostResponse> myPosts,
                                  java.util.List<FollowedStationResponse> followedStations,
                                  java.util.List<PostResponse> followedStationPosts) {
    }

    /** 公開的評分統計：平均分（無人評分時為 null）與評分人數。 */
    public record RatingSummary(Long postId, Double averageRating, long ratingCount) {
    }
}
