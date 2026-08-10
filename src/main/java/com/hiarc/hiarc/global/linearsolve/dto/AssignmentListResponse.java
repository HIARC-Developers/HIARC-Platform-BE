package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 과제·이벤트 목록. 명세서 §4.3 — {@code GET /assignments}.
 *
 * <p>과제 ID 를 하드코딩하지 않기 위한 엔드포인트다. URL 에서 추출한 ID 를 이 목록으로 검증해도 된다.
 */
public record AssignmentListResponse(List<AssignmentSummary> results) {}
