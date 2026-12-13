package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {
    Page<Post> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    List<Post> findByStationIdOrderByCreatedAtDescIdDesc(Long stationId);

    /** 個人頁：登入者自己的貼文，最新在前。 */
    List<Post> findByUserOrderByCreatedAtDescIdDesc(User user);

    /** 個人頁：追蹤車站（含同名轉乘 entry）的最新貼文，最新在前。 */
    List<Post> findByStationIdInOrderByCreatedAtDescIdDesc(java.util.Collection<Long> stationIds);

    /**
     * 某使用者在某車站已上傳的照片總數（不是貼文數：第 6 步起一篇可帶 2 張，
     * 每人每站最多 1 張的規則照照片數算）。
     */
    @Query("select count(ph) from Post p join p.photos ph where p.user = :user and p.station = :station")
    long countPhotosByUserAndStation(@Param("user") User user, @Param("station") Station station);
}
