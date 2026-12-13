package com.yensf.mrtmap.controller;

import com.yensf.mrtmap.dto.Dtos.FollowedStationResponse;
import com.yensf.mrtmap.dto.Dtos.ProfileResponse;
import com.yensf.mrtmap.dto.Dtos.StationFollowResponse;
import com.yensf.mrtmap.service.ProfileService;
import com.yensf.mrtmap.service.VerifiedUserGuard;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 追蹤車站與個人頁，全部需登入（/api/me/** 未帶有效 token 回 401）。
 * 追蹤／取消追蹤都是冪等操作，重複呼叫不會產生重複紀錄。
 * 追蹤需 email 已驗證（舊帳號無 email 放行），未驗證回 403；取消追蹤不受限。
 */
@RestController
@RequestMapping("/api/me")
public class ProfileController {

    private final ProfileService profileService;
    private final VerifiedUserGuard verifiedUserGuard;

    public ProfileController(ProfileService profileService, VerifiedUserGuard verifiedUserGuard) {
        this.profileService = profileService;
        this.verifiedUserGuard = verifiedUserGuard;
    }

    /** 個人頁：自己的貼文、追蹤車站、追蹤車站的最新貼文。 */
    @GetMapping("/profile")
    public ProfileResponse profile(Authentication authentication) {
        return profileService.profile(authentication.getName());
    }

    /** 我追蹤的車站清單。 */
    @GetMapping("/follows")
    public List<FollowedStationResponse> myFollows(Authentication authentication) {
        return profileService.myFollows(authentication.getName());
    }

    /** 追蹤車站（冪等，需 email 已驗證）。 */
    @PostMapping("/follows/{stationId}")
    public StationFollowResponse follow(Authentication authentication, @PathVariable long stationId) {
        verifiedUserGuard.requireVerified(authentication.getName());
        return profileService.follow(authentication.getName(), stationId);
    }

    /** 取消追蹤車站（冪等）。 */
    @DeleteMapping("/follows/{stationId}")
    public StationFollowResponse unfollow(Authentication authentication, @PathVariable long stationId) {
        return profileService.unfollow(authentication.getName(), stationId);
    }
}
