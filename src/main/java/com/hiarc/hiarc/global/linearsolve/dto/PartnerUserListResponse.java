package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 티어 배치 조회 응답. 명세서 §4.1 — {@code GET /users?handles=a,b,c}.
 *
 * <p><b>명세 공백</b>: 문서는 "다건은 {@code ?handles=a,b,c} 배치 조회를 함께 지원한다"고만 적었고 응답 형태를 보여 주지 않는다. 단건 응답의 배열을 담은 봉투로
 * 가정했다 — 실제 형태를 받는 대로 교정하고 LinearSolve 에 확인할 것.
 */
public record PartnerUserListResponse(List<PartnerUserResponse> results) {}
