package com.yensf.mrtmap.service;

import com.yensf.mrtmap.dto.Dtos.FollowedStationResponse;
import com.yensf.mrtmap.dto.Dtos.PostResponse;
import com.yensf.mrtmap.dto.Dtos.ProfileResponse;
import com.yensf.mrtmap.dto.Dtos.StationFollowResponse;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.model.StationFollow;
import com.yensf.mrtmap.model.User;
import com.yensf.mrtmap.repository.PostRepository;
import com.yensf.mrtmap.repository.StationFollowRepository;
import com.yensf.mrtmap.repository.StationRepository;
import com.yensf.mrtmap.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 追蹤車站與個人頁。追蹤與登入帳號綁定存資料庫，重新登入仍保留；
 * 未登入由 SecurityConfig 擋下（/api/me/** 需認證）。
 * 轉乘站同名多筆 entry 視為同一實體站：追蹤任一 entry 即追蹤該站，
 * 重複追蹤（含追蹤同名另一 entry）不產生重複紀錄，取消追蹤會移除同名全部紀錄。
 */
@Service
public class ProfileService {

    /** 個人頁追蹤車站最新貼文最多回幾篇。 */
    public static final int FOLLOWED_POSTS_LIMIT = 20;

    private final UserRepository userRepository;
    private final StationRepository stationRepository;
    private final StationFollowRepository followRepository;
    private final PostRepository postRepository;
    private final PostService postService;

    public ProfileService(UserRepository userRepository,
                          StationRepository stationRepository,
                          StationFollowRepository followRepository,
                          PostRepository postRepository,
                          PostService postService) {
        this.userRepository = userRepository;
        this.stationRepository = stationRepository;
        this.followRepository = followRepository;
        this.postRepository = postRepository;
        this.postService = postService;
    }

    /** 追蹤車站（冪等：已追蹤同一實體站時不新增紀錄，直接回 following=true）。車站不存在回 404。 */
    @Transactional
    public StationFollowResponse follow(String username, long stationId) {
        User user = requireUser(username);
        Station station = requireStation(stationId);
        boolean already = followRepository.findByUserOrderByCreatedAtDescIdDesc(user).stream()
                .anyMatch(f -> f.getStation().getName().equals(station.getName()));
        if (!already) {
            followRepository.save(new StationFollow(user, station));
        }
        return StationFollowResponse.of(station, true);
    }

    /** 取消追蹤（冪等：本來沒追蹤也回 following=false）。車站不存在回 404。 */
    @Transactional
    public StationFollowResponse unfollow(String username, long stationId) {
        User user = requireUser(username);
        Station station = requireStation(stationId);
        List<StationFollow> mine = followRepository.findByUserOrderByCreatedAtDescIdDesc(user).stream()
                .filter(f -> f.getStation().getName().equals(station.getName()))
                .toList();
        followRepository.deleteAll(mine);
        return StationFollowResponse.of(station, false);
    }

    /** 我追蹤的車站清單（同名去重，最新追蹤在前）。 */
    @Transactional(readOnly = true)
    public List<FollowedStationResponse> myFollows(String username) {
        User user = requireUser(username);
        return dedupeByStationName(followRepository.findByUserOrderByCreatedAtDescIdDesc(user))
                .stream().map(FollowedStationResponse::of).toList();
    }

    /**
     * 個人頁：自己的貼文（只查登入者本人）＋追蹤車站清單＋追蹤車站的最新貼文
     * （含同名轉乘 entry 的貼文，最新在前，最多 {@value #FOLLOWED_POSTS_LIMIT} 篇）。
     * 沒有貼文或沒追蹤車站時回空清單，前端顯示空狀態。
     */
    @Transactional(readOnly = true)
    public ProfileResponse profile(String username) {
        User user = requireUser(username);
        List<PostResponse> myPosts = postRepository.findByUserOrderByCreatedAtDescIdDesc(user)
                .stream().map(post -> postService.toResponse(post, user.getUsername())).toList();

        List<StationFollow> follows = dedupeByStationName(
                followRepository.findByUserOrderByCreatedAtDescIdDesc(user));
        List<FollowedStationResponse> followedStations = follows.stream()
                .map(FollowedStationResponse::of).toList();

        List<PostResponse> followedPosts = List.of();
        if (!follows.isEmpty()) {
            Set<String> names = follows.stream()
                    .map(f -> f.getStation().getName()).collect(Collectors.toSet());
            List<Long> stationIds = stationRepository.findByNameIn(names).stream()
                    .map(Station::getId).toList();
            followedPosts = postRepository.findByStationIdInAndHiddenFalseOrderByCreatedAtDescIdDesc(stationIds)
                    .stream().limit(FOLLOWED_POSTS_LIMIT)
                    .map(post -> postService.toResponse(post, user.getUsername())).toList();
        }
        return new ProfileResponse(user.getUsername(), myPosts, followedStations, followedPosts);
    }

    private static List<StationFollow> dedupeByStationName(List<StationFollow> follows) {
        Map<String, StationFollow> byName = new LinkedHashMap<>();
        for (StationFollow follow : follows) {
            byName.putIfAbsent(follow.getStation().getName(), follow);
        }
        return List.copyOf(byName.values());
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private Station requireStation(long stationId) {
        return stationRepository.findById(stationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Station not found: " + stationId));
    }
}
