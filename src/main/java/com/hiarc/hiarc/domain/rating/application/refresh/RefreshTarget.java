package com.hiarc.hiarc.domain.rating.application.refresh;

import java.time.LocalDate;

/**
 * 갱신 시작 시점의 회원 상태. solved.ac 를 부르는 동안 트랜잭션을 열어 두지 않도록 값만 복사
 *
 * @param feedCursorEventId 마지막으로 반영한 피드 이벤트. 처음 갱신하는 회원이면 {@code null}
 */
public record RefreshTarget(
        long memberV3Id,
        String handle,
        long semesterId,
        long semesterMemberV3Id,
        LocalDate semesterStartDate,
        Long feedCursorEventId) {}
