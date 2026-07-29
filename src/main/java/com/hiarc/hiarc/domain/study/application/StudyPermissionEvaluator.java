package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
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
    private final SemesterQueryService semesterQueryService;

    public boolean isInstructor(Long studyId) {
        return memberUtil
                .getCurrentMember()
                .map(member -> {
                    // ADMIN 권한이 있으면 true
                    if (member.getMemberRole() == MemberRole.ADMIN) {
                        return true;
                    }

                    Study study = studyRepository
                            .findById(studyId)
                            .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

                    // 강사가 아니면 false
                    if (!study.getInstructor().equals(member)) {
                        return false;
                    }

                    Semester currentSemester = semesterQueryService
                            .getCurrentSemester()
                            .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

                    // 해당 학기에 열람 중이라면
                    if (currentSemester.equals(study.getSemester())) {
                        return true;
                    }
                    return false;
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
