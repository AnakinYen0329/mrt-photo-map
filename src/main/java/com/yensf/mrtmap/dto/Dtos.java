package com.yensf.mrtmap.dto;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.Rating;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public class Dtos {

    public record AuthRequest(
            @NotBlank String username,
            @NotBlank @Size(min = 6, message = "password must be at least 6 characters") String password) {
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

    /** 公開的評分統計：平均分（無人評分時為 null）與評分人數。 */
    public record RatingSummary(Long postId, Double averageRating, long ratingCount) {
    }
}
