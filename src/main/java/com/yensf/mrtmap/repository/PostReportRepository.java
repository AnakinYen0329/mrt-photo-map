package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.Post;
import com.yensf.mrtmap.model.PostReport;
import com.yensf.mrtmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PostReportRepository extends JpaRepository<PostReport, Long> {
    boolean existsByPostAndReporter(Post post, User reporter);

    long countByPost(Post post);

    List<PostReport> findByPost(Post post);

    List<PostReport> findAllByOrderByCreatedAtDescIdDesc();

    void deleteByPost(Post post);
}
