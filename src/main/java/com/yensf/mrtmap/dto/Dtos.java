package com.yensf.mrtmap.dto;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.Rating;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.model.StationFollow;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public class Dtos {

    public record AuthRequest(
            @NotBlank @Size(min = 3, max = 30, message = "username must be 3-30 characters")
            @Pattern(regexp = "^[^\\s\\p{C}]+$", message = "username must not contain whitespace or control characters")
            String username,
            // 上限 72：BCrypt 只處理前 72 bytes，超過的部分等於沒設，明確擋下避免誤解。
            @NotBlank @Size(min = 8, max = 72, message = "password must be 8-72 characters") String password) {
    }

    public record AuthResponse(String token, String username) {
    }

    public record UserResponse(Long id, String username) {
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
            Instant createdAt) {

        public static PostResponse of(Post post, long likeCount, Double averageRating, long ratingCount) {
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
                    post.getCreatedAt());
        }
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
