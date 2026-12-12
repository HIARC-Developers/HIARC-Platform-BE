package com.hiarc.hiarc.domain.study.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 라운드 과제 등록·수정 요청.
 *
 * <p>링크는 받은 그대로 저장하고 형식은 보지 않는다. 빈 링크만 막는다. 예전에는 LinearSolve 링크 해석기가 빈 값을 BOJ4004 로 거절했는데
 * 자동 채점과 함께 해석기를 지웠으므로(#192) 그 몫을 {@code @NotBlank} 가 맡는다.
 */
public record CreateAssignmentRequest(
        @NotBlank String requiredProblemUrl,
        @NotBlank String practiceProblemUrl,
        @NotNull Integer minProblemCount) {}
