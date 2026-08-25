package com.hiarc.hiarc.global.util;

import static com.hiarc.hiarc.domain.common.role.MemberRole.ADMIN;
import static com.hiarc.hiarc.domain.common.role.MemberRole.REGULAR;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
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

    private final MemberRepository memberRepository;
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
    public Optional<Member> getCurrentMember() {
        return getCurrentMemberId().flatMap(memberRepository::findById);
    }

    @Transactional(readOnly = true)
    public void validateLectureAccess(Member member, Study study) {
        if (member == null) {
            throw new GeneralException(ErrorStatus.NOT_APPLIED_STUDY);
        }
        if (member.getMemberRole() == ADMIN) {
            return;
        }
        if (study.getInstructor().equals(member)) {
            return;
        }
        if (studentRepository.findByMemberAndStudy(member, study).isPresent()) {
            return;
        }
        throw new GeneralException(ErrorStatus.NOT_APPLIED_STUDY);
    }

    @Transactional(readOnly = true)
    public void validateStudyAdmin(Member member, Study study) {
        if (member == null) {
            throw new GeneralException(ErrorStatus.ACCESS_DENIED);
        }

        if (member.getMemberRole() != ADMIN) {
            if (member.getMemberRole() != REGULAR) {
                throw new GeneralException(ErrorStatus.ACCESS_DENIED);
            }
            if (!study.getInstructor().equals(member)) {
                throw new GeneralException(ErrorStatus.ACCESS_DENIED);
            }
        }
    }

    @Transactional(readOnly = true)
    public void validateAdmin(Member member) {
        if (member.getMemberRole() != ADMIN) {
            throw new GeneralException(ErrorStatus.ACCESS_DENIED);
        }
    }
}
