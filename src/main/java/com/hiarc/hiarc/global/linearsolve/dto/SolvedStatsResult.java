package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;
import java.util.Map;

/**
 * 200명 단위로 나눠 호출한 {@code solved-stats} 결과를 하나로 합친 값.
 *
 * <p>{@link SolvedStatsResponse} 와 달리 {@code from}/{@code to} 를 담지 않는다 — 호출자가 이미 알고 있는 값이고, 청크마다 같은
 * 값이 반복되기 때문이다.
 *
 * @param users 키는 <b>정규화된 핸들</b>. 요청에 보낸 문자열과 대소문자가 다를 수 있다.
 * @param missingHandles 없거나 팀 밖인 핸들. 비어 있지 않으면 호출자가 명단을 점검해야 한다.
 */
public record SolvedStatsResult(Map<String, UserSolvedStats> users, List<String> missingHandles) {}
