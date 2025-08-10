package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;

public record MyStudyResponse(List<MyStudyDto> studies) {

    public static record MyStudyDto(Long studyId, String name, String role) {
        public static MyStudyDto of(Study study, String role) {
            return new MyStudyDto(study.getId(), study.getName(), role);
        }
    }
}
