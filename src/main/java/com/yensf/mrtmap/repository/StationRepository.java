package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.Station;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface StationRepository extends JpaRepository<Station, Long> {
    /** 同名車站 entry（轉乘站多筆視為同一實體站）。 */
    List<Station> findByName(String name);

    List<Station> findByNameIn(Collection<String> names);
}
