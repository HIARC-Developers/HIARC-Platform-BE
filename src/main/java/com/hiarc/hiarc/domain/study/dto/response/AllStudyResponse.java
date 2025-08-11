package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;

public record AllStudyResponse(Long id, String name, String instructor) {

    public static AllStudyResponse of(Study study, String instructor) {
        return new AllStudyResponse(study.getId(), study.getName(), instructor);
    }
}
