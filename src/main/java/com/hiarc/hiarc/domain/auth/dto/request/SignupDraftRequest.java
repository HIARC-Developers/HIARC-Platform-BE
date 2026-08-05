package com.hiarc.hiarc.domain.auth.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import java.util.List;

/**
 * 제출 전 가입 폼 스냅샷.
 *
 * <p>{@link SignupRequest} 와 필드는 같지만 <b>검증 애노테이션이 없다</b> — 작성 도중의 부분 입력을 그대로 받는 것이 목적이라, 여기서 필수값을 요구하면 중간
 * 저장 자체가 불가능해진다. 값의 유효성은 최종 제출 시점에 {@code SignupRequest} 가 판정한다.
 */
public record SignupDraftRequest(
        String name,
        String phoneAddress,
        String studentId,
        String department,
        Boolean isDoubleMajor,
        Grade grade,
        AbsenceStatus absenceStatus,
        List<String> languages,
        String languageLevel,
        List<String> motivations,
        String expectedActivity) {}
