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
