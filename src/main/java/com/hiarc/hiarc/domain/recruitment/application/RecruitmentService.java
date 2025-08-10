package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentDetailResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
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
        Semester currentRecruitingSemester =
                semesterUtil.getCurrentRecruitingSemester().orElseThrow(() -> new RuntimeException("현재 학회 모집중이 아닙니다."));

        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member currentMember =
                memberRepository.findById(currentMemberId).orElseThrow(() -> new RuntimeException("Member not found"));

        if (semesterMemberRepository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            throw new RuntimeException("이미 신청을 완료했습니다.");
        }

        semesterMemberRepository.save(
                SemesterMember.createPendingSemesterMember(currentRecruitingSemester, currentMember));
    }

    @Transactional
    public RecruitmentDetailResponse getRecruitmentDetail() {
        Semester currentRecruitingSemester =
                semesterUtil.getCurrentRecruitingSemester().orElseThrow(() -> new RuntimeException("현재 학회 모집중이 아닙니다."));

        return RecruitmentDetailResponse.of(currentRecruitingSemester.getRecruitment());
    }
}
