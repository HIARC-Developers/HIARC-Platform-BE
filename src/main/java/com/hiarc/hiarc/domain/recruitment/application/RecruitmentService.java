package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecruitmentService {

    private final MemberUtil memberUtil;
    private final SemesterQueryService semesterQueryService;
    private final MemberV3Repository memberV3Repository;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final SemesterRepository semesterRepository;

    @Transactional(readOnly = true)
    public RecruitmentApplyResponse getApplicationInfo() {
        Semester currentRecruitingSemester = semesterQueryService
                .getCurrentRecruitingSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS));

        Long currentMemberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 currentMember = memberV3Repository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 학회 신청을 한 사람인지 확인
        SemesterMemberV3 semesterMember = semesterMemberV3Repository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_NOT_APPLIED));

        return new RecruitmentApplyResponse(
                currentMember.getAbsenceStatus() == AbsenceStatus.MILITARY_LEAVE
                        ? currentRecruitingSemester.getRecruitment().getMilitaryDescription()
                        : currentRecruitingSemester.getRecruitment().getGeneralDescription(),
                currentRecruitingSemester.getRecruitment().getGreetingDescription());
    }

    @Transactional
    public void readNotification(Long semesterId) {
        MemberV3 currentMember = memberUtil.getCurrentMemberOrThrow();

        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        SemesterMemberV3 semesterMember = semesterMemberV3Repository
                .findBySemesterAndMember(semester, currentMember)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_NOT_APPLIED));

        if (semesterMember.getApplicationStatus() != ApplicationStatus.APPROVED) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_NOT_APPROVED);
        }

        semesterMember.readApprovedNotification();
    }
}
