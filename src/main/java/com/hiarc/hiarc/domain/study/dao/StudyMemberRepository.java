package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.StudyMember;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyMemberRepository extends JpaRepository<StudyMember, Long> {

    List<StudyMember> findByMemberId(Long memberId);
}
