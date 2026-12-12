package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.Station;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StationRepository extends JpaRepository<Station, Long> {
}
