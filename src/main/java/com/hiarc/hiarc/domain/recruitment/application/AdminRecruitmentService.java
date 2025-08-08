package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitingMemberUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentCreateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitingMemberResponse;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentDetailResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.global.util.RecruitmentUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRecruitmentService {

    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterUtil semesterUtil;
    private final RecruitmentUtil recruitmentUtil;

    @Transactional
    public void createRecruitment(Long semesterId, RecruitmentCreateRequest request) {
        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        if (semesterUtil.getCurrentRecruitingSemester().isPresent()) {
            throw new RuntimeException("이미 모집 중인 학기가 존재합니다.");
        }

        if (semester.getRecruitment().isRecruitingNow()) {
            throw new RuntimeException("이미 모집 중입니다.");
        }

        recruitmentUtil.validateRecruitmentTime(request.startDate(), request.endDate());

        SemesterRecruitment previousRecruitment = semesterUtil
                .findPreviousSemester(semester)
                .orElse(Semester.createEmptySemester())
                .getRecruitment();

        SemesterRecruitment recruitment = new SemesterRecruitment(
                previousRecruitment.getGeneralDescription(),
                previousRecruitment.getMilitaryDescription(),
                previousRecruitment.getGreetingDescription(),
                new DateRange(request.startDate(), request.endDate()));

        semester.updateRecruitment(recruitment);
    }

    @Transactional(readOnly = true)
    public RecruitmentDetailResponse getRecruitmentDetail(Long semesterId) {
        if (semesterId == null) {
            semesterId = semesterUtil
                    .getCurrentSemester()
                    .orElseThrow(() -> new RuntimeException("학기가 존재하지 않습니다."))
                    .getId();
        }

        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        return RecruitmentDetailResponse.of(semester.getRecruitment());
    }

    @Transactional
    public void updateRecruitment(Long semesterId, RecruitmentUpdateRequest request) {
        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        if (!semester.getRecruitment().isRecruitingNow()) {
            throw new RuntimeException("모집 중인 학기가 아닙니다.");
        }

        recruitmentUtil.validateRecruitmentTime(request.startDate(), request.endDate());

        semester.getRecruitment()
                .update(
                        new DateRange(request.startDate(), request.endDate()),
                        request.generalDescription(),
                        request.militaryDescription(),
                        request.greetingDescription());
    }

    @Transactional(readOnly = true)
    public Page<RecruitingMemberResponse> getRecruitingMembers(Long semesterId, Pageable pageable) {
        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        return semesterMemberRepository.findBySemester(semester, pageable).map(RecruitingMemberResponse::from);
    }

    @Transactional
    public void updateRecruitingMember(Long semesterId, Long memberId, RecruitingMemberUpdateRequest request) {
        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        Member member = memberRepository.findById(memberId).orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));

        SemesterMember semesterMember = semesterMemberRepository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new RuntimeException("신청한 회원이 아닙니다."));

        semesterMember.updateApplicationStatus(request.applicationStatus());
    }
}
