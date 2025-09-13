package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

public interface SeasonScoreRepository extends CrudRepository<SeasonScore, Long>, SeasonScoreRepositoryCustom {

    Optional<SeasonScore> findByRatingAndSeason(Rating rating, Season season);

    @Query(
            """
            SELECT ss
            FROM SeasonScore ss
            JOIN FETCH ss.season s
            WHERE ss.rating = :rating
            ORDER BY s.dateTimeRange.startDateTime DESC
            """)
    List<SeasonScore> findAllByRating(Rating rating);

    List<SeasonScore> findAllBySeasonAndDivisionOrderByScoreDesc(Season season, Division division);
}
