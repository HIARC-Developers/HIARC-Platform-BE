package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import com.hiarc.hiarc.global.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StudyPermissionEvaluator {

    private final StudyMemberRepository studyMemberRepository;

    public boolean isInstructor(Authentication authentication, Long studyId) {
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long memberId = userPrincipal.getMemberId();

        return studyMemberRepository
                .findByStudyIdAndMemberId(studyId, memberId)
                .map(studyMember -> studyMember.getStudyRole() == StudyRole.INSTRUCTOR)
                .orElse(false);
    }

    public boolean isStudyMember(Authentication authentication, Long studyId) {
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long memberId = userPrincipal.getMemberId();

        return studyMemberRepository.existsByStudyIdAndMemberId(studyId, memberId);
    }
}
