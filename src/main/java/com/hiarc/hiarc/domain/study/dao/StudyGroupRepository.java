package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.StudyGroup;
import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface StudyGroupRepository extends CrudRepository<StudyGroup, Long> {

    /**
     * 스터디의 전체 조를 id 순으로.
     *
     * <p>LinearSolve 명단은 full-sync 라 <b>일부만 넘기면 빠진 조가 제외</b>된다. 정렬을 고정하는 것은 같은 편성이 매번 같은 순서로
     * 전송돼 요청·로그를 대조하기 쉽게 하기 위해서다.
     */
    List<StudyGroup> findAllByStudyIdOrderById(Long studyId);
}
