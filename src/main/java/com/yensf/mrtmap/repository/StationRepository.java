package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.Station;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StationRepository extends JpaRepository<Station, Long> {
    /** 同名車站 entry（轉乘站多筆視為同一實體站）。 */
    List<Station> findByName(String name);

    List<Station> findByNameIn(Collection<String> names);

    /** 以車站代碼查（demo 種子用，例如 R28）。 */
    Optional<Station> findByCode(String code);
}
