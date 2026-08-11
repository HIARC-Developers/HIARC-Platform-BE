package com.hiarc.hiarc.global.linearsolve.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 기간별 푼 문제 배치 조회 요청. 명세서 §4.2 — {@code POST /users/solved-stats}.
 *
 * <p>조회는 {@code POST} 지만 <b>부수 효과 없는 읽기</b>다. 핸들 목록이 길어 본문으로 받을 뿐이다.
 *
 * <p>제약(호출 전에 {@link com.hiarc.hiarc.global.linearsolve.support.LinearSolveRequestGuard} 가 검증한다):
 *
 * <ul>
 *   <li>{@code handles} 최대 200개
 *   <li>{@code [from, to)} <b>반개구간</b> — from 포함, to 미포함
 *   <li>조회 기간 최대 1일 (초과 시 서버가 {@code 422 invalid_range})
 * </ul>
 *
 * @param breakdown {@code "tier"} 를 주면 티어별로 분해해 내려주고, 생략(null)하면 합계만 내려온다.
 */
public record SolvedStatsRequest(List<String> handles, OffsetDateTime from, OffsetDateTime to, String breakdown) {

    /** 티어별 분해를 요청하는 {@code breakdown} 값. */
    public static final String BREAKDOWN_TIER = "tier";

    public static SolvedStatsRequest withTierBreakdown(List<String> handles, OffsetDateTime from, OffsetDateTime to) {
        return new SolvedStatsRequest(handles, from, to, BREAKDOWN_TIER);
    }
}
