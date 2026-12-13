package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.StationFollow;
import com.yensf.mrtmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StationFollowRepository extends JpaRepository<StationFollow, Long> {
    List<StationFollow> findByUserOrderByCreatedAtDescIdDesc(User user);
}
