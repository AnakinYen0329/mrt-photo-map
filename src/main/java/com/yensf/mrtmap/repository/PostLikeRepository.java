package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.PostLike;
import com.yensf.mrtmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {
    boolean existsByPostAndUser(Post post, User user);

    long countByPost(Post post);

    Optional<PostLike> findByPostAndUser(Post post, User user);

    void deleteByPost(Post post);
}
