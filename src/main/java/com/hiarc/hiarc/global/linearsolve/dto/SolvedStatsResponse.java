package com.hiarc.hiarc.global.linearsolve.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 기간별 푼 문제 배치 조회 응답. 명세서 §4.2.
 *
 * <p>"푼 문제" = 해당 기간에 <b>처음</b> 정답 처리된 문제. 이전에 푼 문제를 다시 제출한 로그는 집계에서 빠진다.
 *
 * <p>티어는 <b>풀이 시작 시점</b>의 값이 풀이 기록에 복사되어 있어, 문제 난이도가 나중에 조정되어도 과거 집계가 바뀌지 않는다. 같은 구간을 다시 조회하면 항상 같은 값이
 * 나오므로 <b>백필이 안전하고, 하이아크가 티어 스냅샷을 따로 보관할 필요가 없다</b>.
 *
 * @param users 키는 <b>정규화된 핸들</b>이다. 요청에 보낸 문자열이 아니라 이 키를 매칭 기준으로 삼을 것.
 * @param missingHandles 없거나 팀 밖인 핸들. 일부가 없어도 전체가 실패하지 않으므로 <b>반드시 처리</b>해야 한다.
 */
public record SolvedStatsResponse(
        OffsetDateTime from, OffsetDateTime to, Map<String, UserSolvedStats> users, List<String> missingHandles) {}
