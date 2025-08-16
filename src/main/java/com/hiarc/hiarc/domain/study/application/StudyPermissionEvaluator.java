package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyPermissionEvaluator {

    private final MemberUtil memberUtil;
    private final StudentRepository studentRepository;
    private final StudyRepository studyRepository;

    public boolean isInstructor(Long studyId) {
        return memberUtil
                .getCurrentMember()
                .map(member -> {
                    // ADMIN 권한이 있으면 true
                    // Todo: 중복 제거 (기존 어노테이션에 hasRole(ADMIN) 붙은 부분
                    if (member.getMemberRole().name().equals("ADMIN")) {
                        return true;
                    }
                    // 스터디 강사인지 확인
                    return studyRepository
                            .findById(studyId)
                            .map(study -> study.getInstructor().equals(member))
                            .orElse(false);
                })
                .orElse(false);
    }

    public boolean isStudent(Long studyId) {
        return memberUtil
                .getCurrentMember()
                .map(member -> studentRepository.existsByStudyIdAndMemberId(studyId, member.getId()))
                .orElse(false);
    }
}
