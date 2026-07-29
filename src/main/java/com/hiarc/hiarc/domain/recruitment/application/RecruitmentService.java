package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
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
    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterRepository semesterRepository;

    @Transactional(readOnly = true)
    public RecruitmentApplyResponse getApplicationInfo() {
        Semester currentRecruitingSemester = semesterQueryService
                .getCurrentRecruitingSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS));

        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 학회 신청을 한 사람인지 확인
        SemesterMember semesterMember = semesterMemberRepository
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
        Member currentMember =
                memberUtil.getCurrentMember().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        SemesterMember semesterMember = semesterMemberRepository
                .findBySemesterAndMember(semester, currentMember)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_NOT_APPLIED));

        if (semesterMember.getApplicationStatus() != ApplicationStatus.APPROVED) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_NOT_APPROVED);
        }

        semesterMember.readApprovedNotification();
    }
}
