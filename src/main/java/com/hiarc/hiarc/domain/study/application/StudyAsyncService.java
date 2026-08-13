package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StudyAsyncService {

    private final LinearSolvePartnerService linearSolvePartnerService;
    private final StudyAssignmentService studyAssignmentService;

    @Async
    public void scrapeAndProcessAssignments(Integer round, Assignment assignment, Study study) {
        // 필수·선택 문제셋은 LinearSolve 에서 과제 2건이다 — 각각 조회한다(명세 §4.3).
        // 두 응답을 모두 받은 뒤에 반영한다. 부분 반영은 아무것도 반영하지 않는 것보다 나쁘다.
        ScoreboardResponse required = linearSolvePartnerService.fetchScoreboard(assignment.getRequiredAssignmentId());
        ScoreboardResponse practice = linearSolvePartnerService.fetchScoreboard(assignment.getPracticeAssignmentId());

        studyAssignmentService.updateAssignmentStatus(round, assignment, study, required, practice);
    }
}
