package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.StudyMember;
import java.util.List;

public interface StudyMemberRepositoryCustom {
    List<StudyMember> findStudyMembersWithDetails(Long studyId);
}
