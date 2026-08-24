package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberStatusChangedEvent;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.domain.study.domain.event.StudyProvisionRequestedEvent;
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
    private final MemberRepository memberRepository;
    private final SemesterRepository semesterRepository;
    private final MemberUtil memberUtil;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterQueryService semesterQueryService;
    private final ApplicationEventPublisher eventPublisher;
    private final SemesterMemberApprovalPublisher approvalPublisher;

    @Transactional(readOnly = true)
    public Page<AllStudyResponse> getAllStudies(Long semesterId, Pageable pageable) {
        return studyRepository.findAllWithInstructor(semesterId, pageable);
    }

    @Transactional(readOnly = true)
    public void validateInstructorHandle(HandleValidationRequest request) {
        memberRepository
                .findByLinearSolveHandleIgnoreCase(request.linearSolveHandle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void createStudy(CreateStudyRequest request) {
        Semester semester = semesterRepository
                .findById(request.semesterId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        Member instructor = memberRepository
                .findByLinearSolveHandleIgnoreCase(request.linearSolveHandle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 3. ⭐ 스터디 기간 유효성 검증 로직 (추가된 부분)
        validateDateRanges(
                request.startDate(),
                request.endDate(),
                request.recruitmentStartAt(), // recruitmentStartAt
                request.recruitmentEndAt(), // recruitmentEndAt
                semester);

        // 해당 학기 스터디장은 학회원 자동 승급
        // Member 등급은 직접 쓰지 않고 이벤트로 위임한다 — member 모듈 핸들러가 MemberRolePolicy로 파생(최종 일관성).
        // 발행은 대상 학기가 현재 학기일 때만 한다: 회원 등급은 현재 학기 SemesterMember 기록에서만 파생되기 때문.
        if (semesterMemberRepository
                .findBySemesterAndMember(semester, instructor)
                .isEmpty()) {
            SemesterMember created =
                    semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, instructor));
            if (isCurrentSemester(semester)) {
                eventPublisher.publishEvent(new SemesterMemberStatusChangedEvent(
                        created.getId(), instructor.getId(), ApplicationStatus.APPROVED));
            }
            // LinearSolve 팀 가입은 현재 학기 가드 밖이다 — 팀 소속은 학기와 무관하다(PLAN §3.1).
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

        // 공개 스터디면 LinearSolve 에 프로비저닝한다. 비공개면 리스너가 걸러 낸다(D28).
        eventPublisher.publishEvent(new StudyProvisionRequestedEvent(study.getId()));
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

        // 이름·소개가 바뀌었을 수도, 비공개→공개로 전환됐을 수도 있다. 후자가 이 스터디의 유일한 공개 전환 경로이며
        // 프로비저닝이 여기서 처음 걸린다 — 놓치면 그 스터디의 공지도 영영 동기화되지 않는다(M3-4).
        eventPublisher.publishEvent(new StudyProvisionRequestedEvent(study.getId()));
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

    /** 크로스 모듈 조회 — 등급 파생 이벤트를 현재 학기로 한정하기 위한 읽기 전용 호출. */
    private boolean isCurrentSemester(Semester semester) {
        return semesterQueryService
                .getCurrentSemester()
                .filter(current -> current.getId().equals(semester.getId()))
                .isPresent();
    }
}
