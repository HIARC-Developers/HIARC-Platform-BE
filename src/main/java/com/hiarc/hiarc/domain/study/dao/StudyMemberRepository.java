package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyMemberRepository extends JpaRepository<StudyMember, Long>, StudyMemberRepositoryCustom {

    // TODO: List<StudyMember>로 변경
    Optional<StudyMember> findByStudyAndStudyRole(Study study, StudyRole studyRole);

    Optional<StudyMember> findByStudyIdAndMemberId(Long studyId, Long memberId);

    List<StudyMember> findAllByStudy(Study study);

    List<StudyMember> findByMemberId(Long memberId);

    List<StudyMember> findByMemberAndApplicationStatus(Member member, ApplicationStatus applicationStatus);

    Optional<StudyMember> findByMemberAndStudy(Member member, Study study);

    boolean existsByStudyIdAndMemberId(Long studyId, Long memberId);
}
