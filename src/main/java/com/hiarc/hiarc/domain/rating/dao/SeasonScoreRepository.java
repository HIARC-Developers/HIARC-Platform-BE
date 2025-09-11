package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

public interface SeasonScoreRepository extends CrudRepository<SeasonScore, Long>, SeasonScoreRepositoryCustom {

    Optional<SeasonScore> findByRatingAndSeason(Rating rating, Season season);
}
