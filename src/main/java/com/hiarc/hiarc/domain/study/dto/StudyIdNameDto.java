package com.hiarc.hiarc.domain.study.dto;

import com.hiarc.hiarc.domain.study.domain.Study;

public record StudyIdNameDto(Long studyId, String name) {
    public static StudyIdNameDto of(Study study) {
        return new StudyIdNameDto(study.getId(), study.getName());
    }
}
