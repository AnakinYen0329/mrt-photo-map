package com.yensf.mrtmap.controller;

import com.yensf.mrtmap.dto.Dtos.FeedResponse;
import com.yensf.mrtmap.dto.Dtos.LikeResponse;
import com.yensf.mrtmap.dto.Dtos.PostResponse;
import com.yensf.mrtmap.dto.Dtos.RateRequest;
import com.yensf.mrtmap.dto.Dtos.RatingResponse;
import com.yensf.mrtmap.dto.Dtos.RatingSummary;
import com.yensf.mrtmap.security.RateLimiter;
import com.yensf.mrtmap.service.PostService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

/**
 * 貼文、動態牆、按讚、照片評分（1-10 分）。
 * 按讚為冪等操作：同一使用者對同一貼文重複按讚不會重複計數，第二次回 200 且讚數不變
 * （post_likes 表有 post_id + user_id 唯一約束做第二層保障；第 2 步不提供取消讚）。
 * 評分也是一人一票：再評一次是改分數，不會多算一票。
 * 留言功能已移除（2026-12-11 用戶要求改為評分制）。
 */
@RestController
public class PostController {

    private final PostService postService;
    private final RateLimiter rateLimiter;

    public PostController(PostService postService, RateLimiter rateLimiter) {
        this.postService = postService;
        this.rateLimiter = rateLimiter;
    }

    /**
     * 上傳一篇貼文（第 6 步起可帶 1-2 張照片）：multipart 欄位 {@code photos} 可重複帶
     * 1-2 個檔案；舊版單張欄位 {@code photo} 仍相容，兩者可併用，總數一樣 1-2 張。
     */
    @PostMapping("/api/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse uploadPost(Authentication authentication,
                                   @RequestParam long stationId,
                                   @RequestParam(required = false) String caption,
                                   @RequestParam(value = "photos", required = false) List<MultipartFile> photos,
                                   @RequestParam(value = "photo", required = false) MultipartFile photo) {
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

    /** 動態牆：公開，最新貼文在前，分頁 page（預設 0）、size（預設 20）。回傳固定結構的 FeedResponse，避免直接序列化 Spring Data Page。 */
    @GetMapping("/api/feed")
    public FeedResponse feed(@RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size) {
        Page<PostResponse> result = postService.feed(page, size);
        return new FeedResponse(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    /** 某車站的貼文：公開，最新在前；車站不存在回 404。 */
    @GetMapping("/api/stations/{id}/posts")
    public List<PostResponse> postsByStation(@PathVariable long id) {
        return postService.postsByStation(id);
    }

    @PostMapping("/api/posts/{id}/like")
    public LikeResponse likePost(Authentication authentication, @PathVariable long id) {
        return postService.likePost(authentication.getName(), id);
    }

    /** 照片評分：需登入，{"score":8}，1-10 分，超出範圍回 400；一人一票，再評是改分數。 */
    @PostMapping("/api/posts/{id}/rate")
    public RatingResponse ratePost(Authentication authentication, @PathVariable long id,
                                   @Valid @RequestBody RateRequest request) {
        return postService.ratePost(authentication.getName(), id, request.score());
    }

    /** 評分統計：公開，平均分與評分人數；貼文不存在回 404。 */
    @GetMapping("/api/posts/{id}/ratings")
    public RatingSummary ratingSummary(@PathVariable long id) {
        return postService.ratingSummary(id);
    }
}
