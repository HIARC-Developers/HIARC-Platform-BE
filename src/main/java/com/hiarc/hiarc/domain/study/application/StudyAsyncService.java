package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 과제 채점의 비동기 진입점.
 *
 * <p><b>왜 여기서 예외를 잡는가.</b> 이 메서드는 {@code @Async} + {@code void} 다. 예외를 그대로 던지면 Spring 의 기본
 * {@code AsyncUncaughtExceptionHandler} 가 받아 로그 한 줄을 남기지만, 어느 스터디의 몇 회차가 왜 실패했는지는 남지 않는다. 강사 입장에서는
 * 버튼을 눌렀는데 아무 일도 일어나지 않은 것과 구별되지 않는다. 그래서 실패를 <b>여기서</b> 맥락과 함께 남긴다.
 *
 * <p><b>자동 재시도는 하지 않는다.</b> 파트너 API 정책이 그렇다(429 + {@code Retry-After}). 재시도는 강사가 같은 엔드포인트를 다시 눌러서 한다 —
 * 예전 BOJ 스크래핑이 무음으로 5회 재시도하던 것과 반대 방향이다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudyAsyncService {

    private final LinearSolvePartnerService linearSolvePartnerService;
    private final StudyAssignmentService studyAssignmentService;

    @Async
    public void fetchAndProcessAssignments(Integer round, Assignment assignment, Study study) {
        String requiredAssignmentId = assignment.getRequiredAssignmentId();
        String practiceAssignmentId = assignment.getPracticeAssignmentId();

        try {
            // 필수·선택 문제셋은 LinearSolve 에서 과제 2건이다 — 각각 조회한다(명세 §4.3).
            // 두 응답을 모두 받은 뒤에 반영한다. 하나라도 실패하면 아무것도 반영하지 않고 과제도 잠그지 않는다 —
            // 절반만 채점된 상태로 잠기면 강사가 되돌릴 방법이 없다.
            ScoreboardResponse required = linearSolvePartnerService.fetchScoreboard(requiredAssignmentId);
            ScoreboardResponse practice = linearSolvePartnerService.fetchScoreboard(practiceAssignmentId);

            studyAssignmentService.updateAssignmentStatus(round, assignment, study, required, practice);
        } catch (GeneralException e) {
            logFailure(e, e.getErrorReason().code(), round, study, requiredAssignmentId, practiceAssignmentId);
        } catch (RuntimeException e) {
            // GeneralException 이 아닌 것 = 우리가 분류하지 못한 실패다. 코드 자리에 UNKNOWN 을 넣어 구분한다.
            logFailure(e, "UNKNOWN", round, study, requiredAssignmentId, practiceAssignmentId);
        }
    }

    private void logFailure(
            RuntimeException e,
            String errorCode,
            Integer round,
            Study study,
            String requiredAssignmentId,
            String practiceAssignmentId) {
        // 레이트리밋은 사람이 개입할 일이 아니라 잠시 뒤 다시 누르면 되는 상황이라 warn 으로 구분한다.
        // 나머지(스키마 불일치·자격증명·과제 ID 오류)는 누군가 확인해야 하므로 error 다.
        boolean rateLimited =
                ErrorStatus.LINEARSOLVE_RATE_LIMITED.getReason().code().equals(errorCode);
        String message =
                "과제 채점 실패 — studyId={}, round={}, requiredAssignmentId={}, practiceAssignmentId={}, code={}, message={}";

        if (rateLimited) {
            log.warn(
                    message,
                    study.getId(),
                    round,
                    requiredAssignmentId,
                    practiceAssignmentId,
                    errorCode,
                    e.getMessage());
        } else {
            log.error(
                    message,
                    study.getId(),
                    round,
                    requiredAssignmentId,
                    practiceAssignmentId,
                    errorCode,
                    e.getMessage(),
                    e);
        }
    }
}
