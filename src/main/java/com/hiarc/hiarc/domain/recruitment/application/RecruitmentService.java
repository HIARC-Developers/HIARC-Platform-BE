package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentDetailResponse;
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

    @Transactional
    public void applyToClub() {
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

        semesterMemberRepository.save(
                SemesterMember.createPendingSemesterMember(currentRecruitingSemester, currentMember));
    }

    @Transactional
    public RecruitmentDetailResponse getRecruitmentDetail() {
        Semester currentRecruitingSemester = semesterUtil
                .getCurrentRecruitingSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS));

        return RecruitmentDetailResponse.of(currentRecruitingSemester.getRecruitment());
    }
}
