package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.domain.study.domain.vo.ScheduledDay;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AdminStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentDetailResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminStudyService {

    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final MemberRepository memberRepository;
    private final SemesterRepository semesterRepository;
    private final MemberUtil memberUtil;
    private final SemesterMemberRepository semesterMemberRepository;

    @Transactional(readOnly = true)
    public Page<AllStudyResponse> getAllStudies(Long semesterId, Pageable pageable) {
        return studyRepository.findAllWithInstructor(semesterId, pageable);
    }

    @Transactional(readOnly = true)
    public void validateInstructorHandle(BojHandleValidationRequest request) {
        memberRepository
                .findByBojHandle(request.bojHandle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void createStudy(CreateStudyRequest request) {
        Semester semester = semesterRepository
                .findById(request.semesterId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        Member instructor = memberRepository
                .findByBojHandle(request.bojHandle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 3. ⭐ 스터디 기간 유효성 검증 로직 (추가된 부분)
        validateDateRanges(
                request.startDate(),
                request.endDate(),
                request.recruitmentStartAt(), // recruitmentStartAt
                request.recruitmentEndAt(), // recruitmentEndAt
                semester);

        // 해당 학기 스터디장은 학회원 자동 승급
        if (semesterMemberRepository
                .findBySemesterAndMember(semester, instructor)
                .isEmpty()) {
            semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, instructor));
        }

        Study study = Study.builder()
                .name(request.name())
                .instructor(instructor)
                .isGroupStudy(request.isGroupStudy())
                .semester(semester)
                .dateRange(new DateRange(request.startDate(), request.endDate()))
                .scheduledDay(ScheduledDay.from(request.scheduledDays()))
                .startTime(request.startTime())
                .isOnline(request.isOnline())
                .lang(request.lang())
                .introduction(request.introduction())
                .recruitment(new StudyRecruitment(
                        request.precaution(), request.recruitmentStartAt(), request.recruitmentEndAt()))
                .isPublic(request.isPublic())
                .build();

        studyRepository.save(study);
    }

    @Transactional(readOnly = true)
    public AdminStudyInfoResponse getStudyInfo(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        return AdminStudyInfoResponse.from(study);
    }

    @Transactional
    public void updateStudyByAdmin(Long studyId, UpdateStudyRequest request) {

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        study.updateInfo(
                request.startDate(),
                request.endDate(),
                request.scheduledDays() != null ? ScheduledDay.from(request.scheduledDays()) : null,
                request.startTime(),
                request.isOnline(),
                request.lang(),
                request.introduction(),
                request.recruitmentStartAt(),
                request.recruitmentEndAt(),
                request.precaution(),
                request.isPublic());

        validateDateRanges(
                study.getDateRange().getStartDate(),
                study.getDateRange().getEndDate(),
                study.getRecruitment().getStartDate(),
                study.getRecruitment().getEndDate(),
                study.getSemester());
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public List<StudentDetailResponse> getStudyMembers(Long studyId) {
        // 1. 리포지토리에서 엔티티 리스트를 조회
        List<Student> students = studentRepository.findStudyMembersWithDetails(studyId);

        // 2. 서비스에서 DTO 리스트로 변환
        return students.stream()
                .map(StudentDetailResponse::fromEntity) // 메소드 참조로 깔끔하게 변환
                .collect(Collectors.toList());
    }

    private void validateDateRanges(
            LocalDate studyStartDate,
            LocalDate studyEndDate,
            LocalDate recruitmentStartAt,
            LocalDate recruitmentEndAt,
            Semester semester) {

        // 검증 1: 스터디 기간의 시작일이 종료일보다 이전인지 확인
        if (studyStartDate != null && studyEndDate != null && studyStartDate.isAfter(studyEndDate)) {
            throw new GeneralException(ErrorStatus.STUDY_START_AFTER_END);
        }

        // 검증 2: 모집 기간의 시작일이 종료일보다 이전인지 확인
        if (recruitmentStartAt != null && recruitmentEndAt != null && recruitmentStartAt.isAfter(recruitmentEndAt)) {
            throw new GeneralException(ErrorStatus.STUDY_RECRUIT_START_AFTER_END);
        }

        // 검증 3: 모집 종료일이 스터디 종료일 이후가 아닌지 확인
        if (recruitmentEndAt != null && studyEndDate != null && recruitmentEndAt.isAfter(studyEndDate)) {
            throw new GeneralException(ErrorStatus.STUDY_RECRUIT_END_AFTER_STUDY_END);
        }

        // 검증 4: 스터디 기간이 학기 기간 내에 포함되는지 확인
        if (studyStartDate != null
                && studyEndDate != null
                && (studyStartDate.isBefore(semester.getStartDate()) || studyEndDate.isAfter(semester.getEndDate()))) {
            throw new GeneralException(ErrorStatus.STUDY_NOT_IN_SEMESTER);
        }
    }
}
