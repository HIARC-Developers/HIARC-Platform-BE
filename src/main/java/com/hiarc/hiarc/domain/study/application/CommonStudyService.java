package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.application.SemesterService;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommonStudyService {

    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final SemesterService semesterService;

    @Transactional(readOnly = true)
    public List<PublicStudyResponse> getPublicStudy() {
        Semester currentSemester = semesterService.getCurrentSemester();
        List<Study> publicStudies = studyRepository.findBySemesterAndActiveStatusIn(
                currentSemester,
                List.of(ActiveStatus.PRE_OPEN, ActiveStatus.RECRUITING, ActiveStatus.IN_PROGRESS, ActiveStatus.CLOSED));
        List<PublicStudyResponse> response = new ArrayList<>();
        for (Study study : publicStudies) {
            StudyMember instructor = studyMemberRepository.findByStudyAndStudyRole(study, StudyRole.INSTRUCTOR);
            response.add(PublicStudyResponse.from(study, instructor));
        }
        return response;
    }

    private Long getCurrentMemberId() {
        return Long.valueOf(
                SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
