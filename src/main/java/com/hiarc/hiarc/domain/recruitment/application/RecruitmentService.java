package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecruitmentService {

    private final MemberUtil memberUtil;
    private final SemesterUtil semesterUtil;
    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterRepository semesterRepository;

    // Todo: 사용하지 않는 메서드. 삭제 필요.
    @Deprecated
    @Transactional
    public RecruitmentApplyResponse applyToClub() {
        Semester currentRecruitingSemester = semesterUtil
                .getCurrentRecruitingSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS));

        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (semesterMemberRepository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_ALREADY_APPLIED);
        }

        // 군휴학인 경우 바로 승인된 상태로 저장
        SemesterMember semesterMember;
        if (currentMember.getAbsenceStatus() == AbsenceStatus.MILITARY_LEAVE) {
            semesterMember = SemesterMember.createApprovedSemesterMember(currentRecruitingSemester, currentMember);
        } else {
            semesterMember = SemesterMember.createPendingSemesterMember(currentRecruitingSemester, currentMember);
        }

        semesterMemberRepository.save(semesterMember);

        return new RecruitmentApplyResponse(
                currentMember.getAbsenceStatus() == AbsenceStatus.MILITARY_LEAVE
                        ? currentRecruitingSemester.getRecruitment().getMilitaryDescription()
                        : currentRecruitingSemester.getRecruitment().getGeneralDescription(),
                currentRecruitingSemester.getRecruitment().getGreetingDescription());
    }

    @Transactional(readOnly = true)
    public RecruitmentApplyResponse getApplicationInfo() {
        Semester currentRecruitingSemester = semesterUtil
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

        // 승인 대기 상태인지 확인
        if (semesterMember.getApplicationStatus() != ApplicationStatus.PENDING_APPROVAL) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_ALREADY_PROCESSED);
        }

        return new RecruitmentApplyResponse(
                currentMember.getAbsenceStatus() == AbsenceStatus.MILITARY_LEAVE
                        ? currentRecruitingSemester.getRecruitment().getMilitaryDescription()
                        : currentRecruitingSemester.getRecruitment().getGeneralDescription(),
                currentRecruitingSemester.getRecruitment().getGreetingDescription());
    }
}
