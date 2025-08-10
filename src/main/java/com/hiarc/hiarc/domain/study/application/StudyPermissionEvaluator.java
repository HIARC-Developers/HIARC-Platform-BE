package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.global.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StudyPermissionEvaluator {

    private final StudentRepository studentRepository;
    private final StudyRepository studyRepository;

    public boolean isInstructor(Authentication authentication, Long studyId) {
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long memberId = userPrincipal.getMemberId();
        boolean isAdmin = userPrincipal.getAdminRole().equals("ADMIN");

        // 어드민이면 스터디 존재 여부와 상관없이 바로 true를 반환할 수도 있습니다.
        // (정책에 따라 선택)
        if (isAdmin) {
            return true;
        }

        // 어드민이 아닐 경우, 강사인지 확인합니다.
        return studyRepository
                .findById(studyId)
                .map(study -> study.getInstructor().getId().equals(memberId))
                .orElse(false);
    }

    public boolean isStudent(Authentication authentication, Long studyId) {
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long memberId = userPrincipal.getMemberId();

        return studentRepository.existsByStudyIdAndMemberId(studyId, memberId);
    }
}
