// MyStudyDetailResponse.java
package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public record MyStudyDetailResponse(
        Long studyId, String studyName, List<RoundStatusDto> roundStatuses, Integer totalRounds) {

    public static MyStudyDetailResponse of(
            Study study, List<Boolean> attendanceStatus, List<Boolean> assignmentStatus) {

        List<RoundStatusDto> roundStatuses = IntStream.range(1, study.getTotalRound() + 1)
                .mapToObj(round -> RoundStatusDto.of(
                        round,
                        round <= attendanceStatus.size() ? attendanceStatus.get(round - 1) : false,
                        round <= assignmentStatus.size() ? assignmentStatus.get(round - 1) : false))
                .collect(Collectors.toList());

        return new MyStudyDetailResponse(study.getId(), study.getName(), roundStatuses, study.getTotalRound());
    }
}
