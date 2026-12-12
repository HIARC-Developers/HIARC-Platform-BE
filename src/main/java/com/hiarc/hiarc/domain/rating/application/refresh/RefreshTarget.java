package com.hiarc.hiarc.domain.rating.application.refresh;

import java.time.LocalDate;

/**
 * 갱신을 시작할 때 읽어 둔 회원 상태. solved.ac 를 부르는 동안 트랜잭션을 열어 두지 않으려고 값만 옮긴다.
 *
 * @param semesterId 현재 학기
 * @param semesterMemberV3Id 현재 학기에 승인된 이 회원의 학회원 기록
 * @param semesterStartDate 반영 하한을 정하는 학기 시작일
 * @param feedCursorEventId 지난번에 반영한 마지막 피드 이벤트. 처음 갱신하는 회원이면 {@code null}
 */
public record RefreshTarget(
        long memberV3Id,
        String handle,
        long semesterId,
        long semesterMemberV3Id,
        LocalDate semesterStartDate,
        Long feedCursorEventId) {}
