package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.domain.Study;

public record MyStudyResponse(Long studyId, String name, Boolean isInstructor) {

    public static MyStudyResponse from(Study study, MemberV3 member) {
        return new MyStudyResponse(study.getId(), study.getName(), study.isInstructedBy(member));
    }
}
