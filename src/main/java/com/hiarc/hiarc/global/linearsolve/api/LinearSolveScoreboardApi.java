package com.hiarc.hiarc.global.linearsolve.api;

import com.hiarc.hiarc.global.linearsolve.dto.AssignmentListResponse;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;

/**
 * LinearSolve 파트너 API — 과제·이벤트 스코어보드. 명세서 §4.3. 스코프 {@code partner.scoreboard.read}.
 *
 * <p>과제 ID 를 하드코딩하지 않는다. URL 쿼리 파라미터에서 추출하거나 {@link #getAssignments()} 로 조회해 고른다.
 */
public interface LinearSolveScoreboardApi {

    /** 과제·이벤트 목록. 명세서 §4.3. */
    @GetExchange("/assignments/")
    AssignmentListResponse getAssignments();

    /**
     * 과제 스코어보드. 명세서 §4.3.
     *
     * <p>필수·선택 두 문제셋은 <b>과제 2건을 각각 조회</b>해야 한다.
     */
    @GetExchange("/assignments/{assignmentId}/scoreboard/")
    ScoreboardResponse getScoreboard(@PathVariable String assignmentId);
}
