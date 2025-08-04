package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.dto.response.StudyMemberDetailResponse;
import java.util.List;

public interface StudyMemberRepositoryCustom {
    List<StudyMemberDetailResponse> findStudyMembersWithDetails(Long studyId);
}
