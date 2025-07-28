package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyMemberRepository extends JpaRepository<StudyMember, Long> {

    List<StudyMember> findByMemberId(Long memberId);

    // TODO: List<StudyMember>로 변경
    StudyMember findByStudyAndStudyRole(Study study, StudyRole studyRole);
}
