package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;
import java.util.Map;

/**
 * 티어 배치 조회 응답. 명세서 §4.1 — {@code GET /users/?handles=a,b,c}.
 *
 * <p>명세가 응답 형태를 보여 주지 않아 {@code {"results": [...]}} 봉투로 가정했다가 매 틱 스키마 불일치로
 * 실패했다(이슈 #189). 2026-08-26 dev 실측으로 확정한 실제 형태는 §4.2 solved-stats 와 같은 봉투다 —
 * {@code users} 는 <b>정규화된 핸들</b>을 키로 하는 맵이고, LinearSolve 가 모르는 핸들은 요청 실패가 아니라
 * {@code missing_handles} 로 내려온다.
 */
public record PartnerUserListResponse(Map<String, PartnerUserResponse> users, List<String> missingHandles) {}
