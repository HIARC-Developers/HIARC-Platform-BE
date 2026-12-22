package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberStatusChangedEvent;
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
import org.springframework.context.ApplicationEventPublisher;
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
    private final MemberV3Repository memberV3Repository;
    private final SemesterRepository semesterRepository;
    private final MemberUtil memberUtil;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final SemesterQueryService semesterQueryService;
    private final ApplicationEventPublisher eventPublisher;
    private final SemesterMemberApprovalPublisher approvalPublisher;

    @Transactional(readOnly = true)
    public Page<AllStudyResponse> getAllStudies(Long semesterId, Pageable pageable) {
        return studyRepository.findAllWithInstructor(semesterId, pageable);
    }

    @Transactional(readOnly = true)
    public void validateInstructorHandle(HandleValidationRequest request) {
        memberV3Repository
                .findByHandleIgnoreCase(request.handle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void createStudy(CreateStudyRequest request) {
        Semester semester = semesterRepository
                .findById(request.semesterId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        MemberV3 instructor = memberV3Repository
                .findByHandleIgnoreCase(request.handle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        validateDateRanges(
                request.startDate(),
                request.endDate(),
                request.recruitmentStartAt(),
                request.recruitmentEndAt(),
                semester);

        // 스터디장은 해당 학기 학회원으로 자동 승급. MemberV3 등급은 직접 쓰지 않고 이벤트로 위임(최종 일관성).
        // 등급은 현재 학기 기록에서만 파생되므로 등급 이벤트도 현재 학기일 때만 발행
        if (semesterMemberV3Repository
                .findBySemesterAndMember(semester, instructor)
                .isEmpty()) {
            SemesterMemberV3 created = semesterMemberV3Repository.save(
                    SemesterMemberV3.createApprovedSemesterMember(semester, instructor));
            if (isCurrentSemester(semester)) {
                eventPublisher.publishEvent(new SemesterMemberStatusChangedEvent(
                        created.getId(), instructor.getId(), ApplicationStatus.APPROVED));
            }
            // 승인 이벤트는 학기와 무관하게 발행. 근거는 SemesterMemberApprovalPublisher 클래스 주석 참고
            approvalPublisher.publishIfApproved(created);
        }

        Study study = Study.createStudy(
                request.name(),
                instructor,
                request.isGroupStudy(),
                semester,
                new DateRange(request.startDate(), request.endDate()),
                ScheduledDay.from(request.scheduledDays()),
                request.startTime(),
                request.isOnline(),
                request.lang(),
                request.introduction(),
                new StudyRecruitment(request.precaution(), request.recruitmentStartAt(), request.recruitmentEndAt()),
                request.isPublic());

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
        List<Student> students = studentRepository.findStudyMembersWithDetails(studyId);

        return students.stream()
                .map(StudentDetailResponse::fromEntity) // DTO 변환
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

        if (recruitmentEndAt != null && studyEndDate != null && recruitmentEndAt.isAfter(studyEndDate)) {
            throw new GeneralException(ErrorStatus.STUDY_RECRUIT_END_AFTER_STUDY_END);
        }

        if (studyStartDate != null
                && studyEndDate != null
                && (studyStartDate.isBefore(semester.getStartDate()) || studyEndDate.isAfter(semester.getEndDate()))) {
            throw new GeneralException(ErrorStatus.STUDY_NOT_IN_SEMESTER);
        }
    }

    /** 등급 파생 이벤트를 현재 학기로 한정하기 위한 크로스 모듈 읽기 */
    private boolean isCurrentSemester(Semester semester) {
        return semesterQueryService
                .getCurrentSemester()
                .filter(current -> current.getId().equals(semester.getId()))
                .isPresent();
    }
}
