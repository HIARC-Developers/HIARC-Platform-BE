// MyStudyDetailResponse.java
package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;

public record MyStudyDetailResponse(
        Long studyId,
        String studyName,
        String myRole, // "INSTRUCTOR" 또는 "STUDENT"
        List<Boolean> attendanceStatus,
        List<Boolean> assignmentStatus,
        Integer totalRounds) {
    public static MyStudyDetailResponse of(
            Study study, String myRole, List<Boolean> attendanceStatus, List<Boolean> assignmentStatus) {
        return new MyStudyDetailResponse(
                study.getId(), study.getName(), myRole, attendanceStatus, assignmentStatus, study.getTotalRound());
    }
}
