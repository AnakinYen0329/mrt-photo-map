package com.yensf.mrtmap.controller;

import com.yensf.mrtmap.dto.Dtos.FeedResponse;
import com.yensf.mrtmap.dto.Dtos.LikeResponse;
import com.yensf.mrtmap.dto.Dtos.PostResponse;
import com.yensf.mrtmap.dto.Dtos.RateRequest;
import com.yensf.mrtmap.dto.Dtos.RatingResponse;
import com.yensf.mrtmap.dto.Dtos.RatingSummary;
import com.yensf.mrtmap.dto.Dtos.ReportRequest;
import com.yensf.mrtmap.dto.Dtos.ReportResponse;
import com.yensf.mrtmap.dto.Dtos.UpdateCaptionRequest;
import com.yensf.mrtmap.security.RateLimiter;
import com.yensf.mrtmap.service.PostService;
import com.yensf.mrtmap.service.VerifiedUserGuard;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 貼文、動態牆、按讚、照片評分（1-10 分）、編輯/刪除自己的貼文、檢舉。
 * 按讚為 toggle：按過再按一次取消（DELETE /like 亦可取消，冪等）。
 * 評分一人一票：再評一次是改分數，不會多算一票。留言功能已移除（評分制）。
 * 上傳 / 按讚 / 評分 / 檢舉需 email 已驗證（舊帳號無 email 放行），未驗證回 403。
 * 審核隱藏的貼文在公開端點一律 404；作者個人頁仍看得到。
 */
@RestController
public class PostController {

    private final PostService postService;
    private final RateLimiter rateLimiter;
    private final VerifiedUserGuard verifiedUserGuard;

    public PostController(PostService postService, RateLimiter rateLimiter,
                          VerifiedUserGuard verifiedUserGuard) {
        this.postService = postService;
        this.rateLimiter = rateLimiter;
        this.verifiedUserGuard = verifiedUserGuard;
    }

    /**
     * 上傳一篇貼文（每篇 1 張照片）：multipart 欄位 {@code photos} 可重複帶
     * 1 個檔案；舊版單張欄位 {@code photo} 仍相容，兩者併用總數一樣只能 1 張。
     */
    @PostMapping("/api/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse uploadPost(Authentication authentication,
                                   @RequestParam long stationId,
                                   @RequestParam(required = false) String caption,
                                   @RequestParam(value = "photos", required = false) List<MultipartFile> photos,
                                   @RequestParam(value = "photo", required = false) MultipartFile photo) {
        verifiedUserGuard.requireVerified(authentication.getName());
        if (!rateLimiter.tryUpload(authentication.getName())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many uploads, try again later");
        }
        List<MultipartFile> files = new java.util.ArrayList<>();
        if (photos != null) {
            files.addAll(photos);
        }
        if (photo != null && !photo.isEmpty()) {
            files.add(photo);
        }
        return postService.createPost(authentication.getName(), stationId, caption, files);
    }

    /**
     * 動態牆：公開，分頁 page（預設 0）、size（預設 20），
     * sort=latest（最新，預設）/ top（最高分）/ likes（最多讚）。
     * 登入者另外拿到自己的 likedByMe / myScore。
     */
    @GetMapping("/api/feed")
    public FeedResponse feed(Authentication authentication,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size,
                             @RequestParam(defaultValue = "latest") String sort) {
        Page<PostResponse> result = postService.feed(page, size, sort, viewerName(authentication));
        return new FeedResponse(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    /** 某車站的公開貼文：最新在前；車站不存在回 404。 */
    @GetMapping("/api/stations/{id}/posts")
    public List<PostResponse> postsByStation(Authentication authentication, @PathVariable long id) {
        return postService.postsByStation(id, viewerName(authentication));
    }

    /** 編輯自己的貼文說明（限作者，別人 403）。 */
    @PatchMapping("/api/posts/{id}")
    public PostResponse updateCaption(Authentication authentication, @PathVariable long id,
                                      @Valid @RequestBody UpdateCaptionRequest request) {
        return postService.updateCaption(authentication.getName(), id, request.caption());
    }

    /** 刪除自己的貼文（限作者，別人 403），連同照片物件一起刪。 */
    @DeleteMapping("/api/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(Authentication authentication, @PathVariable long id) {
        postService.deletePost(authentication.getName(), id);
    }

    /** 按讚 toggle：沒按過按讚、按過取消。 */
    @PostMapping("/api/posts/{id}/like")
    public LikeResponse likePost(Authentication authentication, @PathVariable long id) {
        verifiedUserGuard.requireVerified(authentication.getName());
        return postService.likePost(authentication.getName(), id);
    }

    /** 取消按讚（冪等）。 */
    @DeleteMapping("/api/posts/{id}/like")
    public LikeResponse unlikePost(Authentication authentication, @PathVariable long id) {
        return postService.unlikePost(authentication.getName(), id);
    }

    /** 照片評分：需登入，{"score":8}，1-10 分，超出範圍回 400；一人一票，再評是改分數。 */
    @PostMapping("/api/posts/{id}/rate")
    public RatingResponse ratePost(Authentication authentication, @PathVariable long id,
                                   @Valid @RequestBody RateRequest request) {
        verifiedUserGuard.requireVerified(authentication.getName());
        return postService.ratePost(authentication.getName(), id, request.score());
    }

    /** 檢舉貼文：理由 SPAM/INAPPROPRIATE/COPYRIGHT/OTHER；同一人重複檢舉 409，達 3 人自動隱藏。 */
    @PostMapping("/api/posts/{id}/report")
    public ReportResponse reportPost(Authentication authentication, @PathVariable long id,
                                     @Valid @RequestBody ReportRequest request) {
        verifiedUserGuard.requireVerified(authentication.getName());
        return postService.reportPost(authentication.getName(), id, request.reason(), request.details());
    }

    /** 評分統計：公開，平均分與評分人數；貼文不存在或被隱藏回 404。 */
    @GetMapping("/api/posts/{id}/ratings")
    public RatingSummary ratingSummary(@PathVariable long id) {
        return postService.ratingSummary(id);
    }

    /** 公開端點的觀看者：未登入（或匿名）回 null，登入回帳號。 */
    private static String viewerName(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return null;
        }
        return authentication.getName();
    }
}
