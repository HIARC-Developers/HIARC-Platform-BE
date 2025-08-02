package com.hiarc.hiarc.global.util;

import static com.hiarc.hiarc.domain.common.role.MemberRole.ADMIN;
import static com.hiarc.hiarc.domain.common.role.MemberRole.REGULAR;
import static com.hiarc.hiarc.domain.study.domain.StudyRole.*;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MemberUtil {

    private final StudyMemberRepository studyMemberRepository;

    public Long getCurrentMemberId() {
        return Long.valueOf(
                SecurityContextHolder.getContext().getAuthentication().getName());
    }

    @Transactional(readOnly = true)
    public void validateStudyAdmin(Member member, Study study) {
        if (member.getMemberRole() != ADMIN) {
            if (member.getMemberRole() != REGULAR) {
                throw new RuntimeException("권한이 없습니다.");
            }
            StudyMember studyMember = studyMemberRepository
                    .findByMemberAndStudy(member, study)
                    .orElseThrow(() -> new RuntimeException("권한이 없습니다."));
            if (studyMember.getStudyRole() != INSTRUCTOR) {
                throw new RuntimeException("권한이 없습니다.");
            }
        }
    }

    @Transactional(readOnly = true)
    public void validateAdmin(Member member) {
        if (member.getMemberRole() != ADMIN) {
            throw new RuntimeException("권한이 없습니다.");
        }
    }
}
