package com.hiarc.hiarc.global.linearsolve.dto;

import java.time.OffsetDateTime;

/**
 * 티어 조회 응답. 명세서 §4.1 — {@code GET /users/{handle}}.
 *
 * <p>{@code handle} 은 <b>정규화된</b> 값으로 내려온다(§3). 요청에 쓴 문자열이 아니라 이 값을 매칭·저장 기준으로 삼을 것.
 */
public record PartnerUserResponse(String handle, PartnerTierDto tier, Integer totalSolved, OffsetDateTime updatedAt) {}
