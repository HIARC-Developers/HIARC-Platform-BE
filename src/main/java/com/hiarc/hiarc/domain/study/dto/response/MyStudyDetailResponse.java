package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;

public record MyStudyDetailResponse(
        Long studyId, String studyName, List<RoundStatusDto> roundStatuses, Integer totalRounds) {

    public static MyStudyDetailResponse of(Study study, List<RoundStatusDto> roundStatuses) {
        return new MyStudyDetailResponse(study.getId(), study.getName(), roundStatuses, roundStatuses.size());
    }
}
