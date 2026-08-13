package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventScoreV2Repository extends JpaRepository<EventScoreV2, Long>, EventScoreV2RepositoryCustom {

    Optional<EventScoreV2> findByEventAndSemesterMember(Event event, SemesterMember semesterMember);
}
