package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.Rating;
import com.yensf.mrtmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RatingRepository extends JpaRepository<Rating, Long> {
    Optional<Rating> findByPostAndUser(Post post, User user);

    List<Rating> findByPost(Post post);

    long countByPost(Post post);

    @Query("select avg(r.score) from Rating r where r.post = :post")
    Double averageScoreByPost(Post post);

    void deleteByPost(Post post);
}
