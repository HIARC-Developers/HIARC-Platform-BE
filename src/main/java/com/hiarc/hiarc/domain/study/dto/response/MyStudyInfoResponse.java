package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.StudyIdNameDto;
import java.util.List;

public record MyStudyInfoResponse(List<StudyIdNameDto> currentStudies, List<StudyIdNameDto> pastStudies) {
    public static MyStudyInfoResponse from(List<Study> currentStudies, List<Study> pastStudies) {
        return new MyStudyInfoResponse(
                currentStudies.stream().map(StudyIdNameDto::of).toList(),
                pastStudies.stream().map(StudyIdNameDto::of).toList());
    }
}
