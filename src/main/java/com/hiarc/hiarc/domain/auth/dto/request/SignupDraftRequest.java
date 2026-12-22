package com.hiarc.hiarc.domain.auth.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import java.util.List;

/**
 * {@link SignupRequest} 와 필드는 같지만 작성 중인 부분 입력을 받아야 하므로 검증 애너테이션 없음(추가하면 중간 저장 불가).
 * 유효성은 최종 제출 시점에 {@code SignupRequest} 가 판정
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
