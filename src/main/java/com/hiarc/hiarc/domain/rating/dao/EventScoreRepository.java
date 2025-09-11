package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.*;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

public interface EventScoreRepository extends CrudRepository<EventScore, Long>, EventScoreRepositoryCustom {

    Optional<EventScore> findByRatingAndEvent(Rating rating, Event event);
}
