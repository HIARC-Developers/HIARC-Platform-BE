package com.hiarc.hiarc.global.util;

import static com.hiarc.hiarc.domain.common.role.MemberRole.ADMIN;
import static com.hiarc.hiarc.domain.common.role.MemberRole.REGULAR;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFailure;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** SecurityContext 기반 현재 사용자 조회기 — 전 모듈 공통 인증 횡단 관심사라 global/util에 의도적으로 잔류(M2-4 결정). */
@Component
@RequiredArgsConstructor
public class MemberUtil {

    private final MemberV3Repository memberV3Repository;
    private final StudentRepository studentRepository;

    public Optional<Long> getCurrentMemberId() {
        SecurityContext context = SecurityContextHolder.getContext();
        if (context == null) return Optional.empty();
        Authentication auth = context.getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return Optional.empty();
        String name = auth.getName();
        if (name == null || "anonymousUser".equals(name)) return Optional.empty();
        try {
            return Optional.of(Long.valueOf(name));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Transactional(readOnly = true)
    public Optional<MemberV3> getCurrentMember() {
        return getCurrentMemberId().flatMap(memberV3Repository::findById);
    }

    /** 현재 로그인 사용자 id. 미인증이면 401 — 필터가 기록한 실패 사유(만료/변조 등)로 세분화된다. */
    public Long getCurrentMemberIdOrThrow() {
        return getCurrentMemberId().orElseThrow(JwtAuthenticationFailure::unauthorized);
    }

    /** 현재 로그인 사용자. 미인증이면 401, 인증됐지만 회원 행이 없으면(탈퇴 등 stale 토큰) 404. */
    @Transactional(readOnly = true)
    public MemberV3 getCurrentMemberOrThrow() {
        return memberV3Repository
                .findById(getCurrentMemberIdOrThrow())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public void validateLectureAccess(MemberV3 member, Study study) {
        if (member == null) {
            throw JwtAuthenticationFailure.unauthorized();
        }
        if (member.getMemberRole() == ADMIN) {
            return;
        }
        if (study.isInstructedBy(member)) {
            return;
        }
        if (studentRepository.findByMemberAndStudy(member, study).isPresent()) {
            return;
        }
        throw new GeneralException(ErrorStatus.NOT_APPLIED_STUDY);
    }

    @Transactional(readOnly = true)
    public void validateStudyAdmin(MemberV3 member, Study study) {
        if (member == null) {
            throw JwtAuthenticationFailure.unauthorized();
        }

        if (member.getMemberRole() != ADMIN) {
            if (member.getMemberRole() != REGULAR) {
                throw new GeneralException(ErrorStatus.FORBIDDEN);
            }
            if (!study.isInstructedBy(member)) {
                throw new GeneralException(ErrorStatus.FORBIDDEN);
            }
        }
    }

    @Transactional(readOnly = true)
    public void validateAdmin(MemberV3 member) {
        if (member == null) {
            throw JwtAuthenticationFailure.unauthorized();
        }
        if (member.getMemberRole() != ADMIN) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
    }
}
