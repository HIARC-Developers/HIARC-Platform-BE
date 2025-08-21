package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Study;

public record MyStudyResponse(Long studyId, String name, Boolean isInstructor) {

    public static MyStudyResponse from(Study study, Member member) {
        return new MyStudyResponse(
                study.getId(), study.getName(), study.getInstructor().equals(member));
    }
}
