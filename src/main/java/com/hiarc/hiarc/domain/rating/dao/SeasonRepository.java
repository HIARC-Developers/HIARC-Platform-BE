package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Season;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeasonRepository extends JpaRepository<Season, Long> {

    @Query("SELECT s FROM Season s WHERE :now BETWEEN s.dateTimeRange.startDateTime AND s.dateTimeRange.endDateTime")
    Optional<Season> findCurrentSeason(@Param("now") LocalDateTime now);
}
