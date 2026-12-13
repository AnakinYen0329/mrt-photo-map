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
    /** 公開動態牆（最新）：排除審核隱藏貼文。 */
    Page<Post> findByHiddenFalseOrderByCreatedAtDescIdDesc(Pageable pageable);

    /** 公開動態牆（最高分）：平均分高到低，無評分排最後，再以新到舊。 */
    @Query(value = """
            select p from Post p left join Rating r on r.post = p
            where p.hidden = false
            group by p
            order by avg(r.score) desc nulls last, count(r) desc, p.createdAt desc, p.id desc
            """,
            countQuery = "select count(p) from Post p where p.hidden = false")
    Page<Post> findVisibleOrderByAverageRatingDesc(Pageable pageable);

    /** 公開動態牆（最多讚）：讚數高到低，再以新到舊。 */
    @Query(value = """
            select p from Post p left join PostLike l on l.post = p
            where p.hidden = false
            group by p
            order by count(l) desc, p.createdAt desc, p.id desc
            """,
            countQuery = "select count(p) from Post p where p.hidden = false")
    Page<Post> findVisibleOrderByLikeCountDesc(Pageable pageable);

    /** 某車站公開貼文：排除隱藏。 */
    List<Post> findByStationIdAndHiddenFalseOrderByCreatedAtDescIdDesc(Long stationId);

    /** 個人頁：登入者自己的貼文（含被隱藏的，作者要看得到並處理），最新在前。 */
    List<Post> findByUserOrderByCreatedAtDescIdDesc(User user);

    /** 個人頁：追蹤車站（含同名轉乘 entry）的最新公開貼文，最新在前。 */
    List<Post> findByStationIdInAndHiddenFalseOrderByCreatedAtDescIdDesc(java.util.Collection<Long> stationIds);

    /**
     * 某使用者在某車站已上傳的照片總數（不是貼文數：每人每站最多 1 張照照片數算）。
     * 隱藏貼文也算，避免被下架後立刻重傳繞過審核；作者自行刪除後才釋放名額。
     */
    @Query("select count(ph) from Post p join p.photos ph where p.user = :user and p.station = :station")
    long countPhotosByUserAndStation(@Param("user") User user, @Param("station") Station station);
}
