package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitingMemberUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentCreateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentUpdateRequest;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.global.util.RecruitmentUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRecruitmentService {

    private final SemesterRepository semesterRepository;
    private final SemesterUtil semesterUtil;
    private final RecruitmentUtil recruitmentUtil;

    @Transactional
    public void createRecruitment(RecruitmentCreateRequest request) {
        Semester semester = semesterRepository
                .findById(request.semesterId())
                .orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        if (semesterUtil.getCurrentRecruitingSemester().isPresent()) {
            throw new RuntimeException("이미 모집 중인 학기가 존재합니다.");
        }

        if (semester.getRecruitment().isRecruitingNow()) {
            throw new RuntimeException("이미 모집 중입니다.");
        }

        recruitmentUtil.validateRecruitmentTime(request.startDateTime(), request.endDateTime());

        SemesterRecruitment previousRecruitment = semesterUtil
                .findPreviousSemester(semester)
                .orElse(Semester.createEmptySemester())
                .getRecruitment();

        SemesterRecruitment recruitment = new SemesterRecruitment(
                previousRecruitment.getGeneralDescription(),
                previousRecruitment.getMilitaryDescription(),
                previousRecruitment.getGreetingDescription(),
                new DateTimeRange(request.startDateTime(), request.endDateTime()));

        semester.updateRecruitment(recruitment);
    }

    /*    public RecruitmentDetailResponse getRecruitmentDetail(Long semesterId) {
        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));
    }*/

    @Transactional
    public void updateRecruitment(RecruitmentUpdateRequest request) {
        Semester semester = semesterRepository
                .findById(request.semesterId())
                .orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        if (!semester.getRecruitment().isRecruitingNow()) {
            throw new RuntimeException("모집 중인 학기가 아닙니다.");
        }

        recruitmentUtil.validateRecruitmentTime(request.startDateTime(), request.endDateTime());

        semester.getRecruitment()
                .update(
                        new DateTimeRange(request.startDateTime(), request.endDateTime()),
                        request.generalDescription(),
                        request.militaryDescription(),
                        request.greetingDescription());
    }

    @Transactional
    public void closeRecruitment(Long semesterId) {
        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

        if (!semester.getRecruitment().isRecruitingNow()) {
            throw new RuntimeException("모집 중인 학기가 아닙니다.");
        }

        semester.getRecruitment().close();
    }

    //    public RecruitingMemberResponse getRecruitingMembers() {}

    public void updateRecruitingMember(Long memberId, RecruitingMemberUpdateRequest request) {}
}
