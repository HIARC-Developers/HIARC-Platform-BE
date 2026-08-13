package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyGroupRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.*;
import com.hiarc.hiarc.domain.study.domain.event.StudyProvisionRequestedEvent;
import com.hiarc.hiarc.domain.study.dto.StudyGroupDto;
import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import com.hiarc.hiarc.domain.study.dto.request.*;
import com.hiarc.hiarc.domain.study.dto.response.*;
import com.hiarc.hiarc.domain.study.dto.response.RoundStatusDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InstructorStudyService {

    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final MemberRepository memberRepository;
    private final SemesterRepository semesterRepository;
    private final LectureRepository lectureRepository;
    private final MemberUtil memberUtil;
    private final StudyGroupRepository studyGroupRepository;
    private final StudyAsyncService studyAsyncService;
    private final ApplicationEventPublisher eventPublisher;

    // 모든 스터디원의 출결/과제 현황 목록 조회 (목록용 DTO 반환)
    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public StudentStatusResponse getStudentsStatus(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Integer totalRounds = Math.toIntExact(lectureRepository.countByStudy(study));

        List<Lecture> lectures = lectureRepository.findAllByStudy(study);

        // 학생 → StudentStatusSimpleResponse 변환 공통 함수
        Function<Student, StudentStatusSimpleResponse> toStudentResponse = student -> {
            List<RoundStatusDto> roundStatuses = lectures.stream()
                    .sorted(Comparator.comparing(Lecture::getRound))
                    .map(lecture -> new RoundStatusDto(
                            lecture.getRound(),
                            student.getAttendance().isActive(lecture.getRound()),
                            student.getAssignment().isActive(lecture.getRound())))
                    .toList();

            return StudentStatusSimpleResponse.of(student, totalRounds, roundStatuses);
        };

        List<Student> students = studentRepository.findAllByStudy(study);

        // 그룹이 없는 학생(true), 그룹이 있는 학생(true)
        Map<Boolean, List<Student>> partitioned =
                students.stream().collect(Collectors.partitioningBy(student -> student.getStudyGroup() == null));

        // 조 있는 학생의 경우
        List<StudyGroupDto> studyGroups =
                partitioned.get(false).stream()
                        .collect(Collectors.groupingBy(Student::getStudyGroup))
                        .entrySet()
                        .stream()
                        .map(entry -> {
                            StudyGroup group = entry.getKey();
                            List<StudentStatusSimpleResponse> studentDtos = entry.getValue().stream()
                                    .sorted(Comparator.comparing(Student::getId))
                                    .map(toStudentResponse)
                                    .toList();

                            return new StudyGroupDto(group.getId(), group.getName(), studentDtos);
                        })
                        .sorted(Comparator.comparing(StudyGroupDto::groupId))
                        .toList();

        // 조 없는 학생의 경우
        List<StudentStatusSimpleResponse> aloneStudents = partitioned.get(true).stream()
                .sorted(Comparator.comparing(Student::getId))
                .map(toStudentResponse)
                .toList();

        return new StudentStatusResponse(studyGroups, aloneStudents);
    }

    // 특정 스터디원의 출결/과제 현황 개별 조회 (상세용 DTO 반환)
    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public StudentStatusDetailResponse getStudentStatus(Long studyId, Long memberId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        List<RoundStatusDto> roundStatuses = lectureRepository.findAllByStudy(study).stream()
                .sorted(Comparator.comparing(Lecture::getRound))
                .map(lecture -> new RoundStatusDto(
                        lecture.getRound(),
                        student.getAttendance().isActive(lecture.getRound()),
                        student.getAssignment().isActive(lecture.getRound())))
                .toList();

        return StudentStatusDetailResponse.of(study, student, roundStatuses); // StudentStatusDetailResponse 사용
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void checkAttendance(Long studyId, CheckAttendanceRequest request) {
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, request.memberId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        student.checkAttendance(request.round(), request.status());
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void updateStudentStatus(Long studyId, Long memberId, UpdateStudentStatusRequest request) {
        // 1. 스터디를 찾습니다.
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 2. 해당 수강생을 찾습니다.
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        // 3. 각 라운드별로 출석과 과제 상태를 업데이트합니다.
        for (RoundStatusDto roundStatus : request.roundStatuses()) {
            Integer round = roundStatus.round();

            // 출석 상태 업데이트
            if (roundStatus.attendanceCompleted() != null) {
                student.updateAttendanceStatus(round, roundStatus.attendanceCompleted());
            }

            // 과제 상태 업데이트
            if (roundStatus.assignmentCompleted() != null) {
                student.updateAssignmentStatus(round, roundStatus.assignmentCompleted());
            }
        }
    }

    @Transactional(readOnly = true)
    public List<StudyMemberDto> findStudyMembersByStudyId(Long studyId) {
        // 1. DTO를 만들기 전, 스터디의 실제 회차 목록을 미리 조회합니다.
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        List<Integer> allRounds =
                study.getLectures().stream().map(Lecture::getRound).sorted().toList();

        // 2. 해당 스터디와 승인된 학생들을 조회합니다.
        List<Student> students = studentRepository.findStudentsByStudyId(studyId);

        return students.stream()
                .map(student -> {
                    Member member = student.getMember();

                    // 3. getStatusAsMap에 조회해둔 전체 회차 목록(allRounds)을 전달합니다.
                    Map<Integer, Boolean> attendanceMap = student.getAttendance() != null
                            ? student.getAttendance().getStatusAsMap(allRounds)
                            : new HashMap<>();

                    Map<Integer, Boolean> assignmentMap = student.getAssignment() != null
                            ? student.getAssignment().getStatusAsMap(allRounds)
                            : new HashMap<>();

                    int attendanceCount = student.getAttendance() != null
                            ? student.getAttendance().getActiveCount()
                            : 0;
                    int assignmentCount = student.getAssignment() != null
                            ? student.getAssignment().getActiveCount()
                            : 0;

                    return new StudyMemberDto(
                            member.getName(),
                            member.getLinearSolveHandle(),
                            member.getStudentId(),
                            member.getPhoneAddress(),
                            member.getEmail(),
                            member.getDepartment(),
                            attendanceMap,
                            attendanceCount,
                            assignmentMap,
                            assignmentCount);
                })
                .collect(Collectors.toList());
    }

    private List<Boolean> createEmptyStatusList(int totalRounds) {
        return new ArrayList<>(Collections.nCopies(totalRounds, false));
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void updateStudyIntroduction(Long studyId, UpdateIntroductionRequest request) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        Study study = studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        study.updateIntroduction(request.introduction());
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void createOrUpdateAssignment(Long studyId, Integer round, CreateAssignmentRequest request) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        Study study = studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        // Lecture를 찾아서 Assignment를 업데이트
        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_ASSIGNED));

        // 잠긴 과제도 재등록할 수 있다. 예전에는 여기서 isAssignmentUpdatable() 로 막았는데, 채점이 끝나면
        // 잠기고 잠금을 푸는 코드가 어디에도 없어 그 회차 과제가 영구히 고정됐다 — 강사가 URL 을 잘못 넣고
        // 채점을 돌린 순간 되돌릴 방법이 없었다. 재등록을 잠금 해제 경로로 삼아 순환을 닫는다.
        Assignment assignment = lecture.getAssignment();
        if (assignment == null) {
            lecture.updateAssignment(Assignment.create(
                    request.requiredProblemUrl(), request.practiceProblemUrl(), request.minProblemCount()));
        } else {
            // 새 객체로 갈아 끼우지 않고 기존 인스턴스를 갱신한다. 갈아 끼우면 isUpdatable 이 조용히 true 로
            // 되살아나, 잠금 해제가 의도인지 사고인지 코드에서 구분되지 않는다 — openForUpdate() 로 명시한다.
            assignment.updateDetails(
                    request.requiredProblemUrl(), request.practiceProblemUrl(), request.minProblemCount());
            assignment.openForUpdate();
        }
        lectureRepository.save(lecture);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void generateAttendanceCode(Long studyId, Integer round, RoundAttendanceRequest request) {
        Study study = studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        try {
            int parsed = Integer.parseInt(request.code());
            if (parsed < 0 || parsed >= 1_000_000) {
                throw new GeneralException(ErrorStatus.INVALID_ATTENDANCE_CODE_INSTRUCTOR);
            }
            lecture.startAttendance(parsed);
        } catch (NumberFormatException e) {
            throw new GeneralException(ErrorStatus.INVALID_ATTENDANCE_CODE_INSTRUCTOR);
        }
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AttendanceCodeResponse getAttendanceCode(Long studyId, Integer round) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        Study study = studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        if (lecture.getAttendanceCode() == null) {
            throw new GeneralException(ErrorStatus.ATTENDANCE_CODE_NOT_FOUND);
        }

        return new AttendanceCodeResponse(lecture.getAttendanceCode());
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void withdrawStudent(Long studyId, Long memberId) {
        // 스터디 존재 여부 확인
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 해당 학생이 스터디에 존재하는지 확인
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        // 학생을 스터디에서 제거
        study.removeMember(student);

        // Student 엔티티 삭제
        studentRepository.delete(student);

        // full-sync 라 제외된 스터디원은 명단을 다시 보내야 LinearSolve 에서도 빠진다.
        eventPublisher.publishEvent(new StudyProvisionRequestedEvent(studyId));
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void createStudyGroup(Long studyId, StudyGroupCreateRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        if (!study.isGroupStudy()) {
            throw new GeneralException(ErrorStatus.NOT_GROUP_STUDY);
        }

        StudyGroup studyGroup = StudyGroup.createStudyGroup(request.groupName(), study);
        studyGroupRepository.save(studyGroup);

        for (String linearSolveHandle : request.linearSolveHandles()) {
            Member member = memberRepository
                    .findByLinearSolveHandleIgnoreCase(linearSolveHandle)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

            Student student = studentRepository
                    .findByMemberAndStudy(member, study)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

            if (student.getStudyGroup() != null) {
                throw new GeneralException(ErrorStatus.HAS_STUDY_GROUP_ALREADY);
            }

            student.updateStudentGroup(studyGroup);
        }

        eventPublisher.publishEvent(new StudyProvisionRequestedEvent(studyId));
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void updateStudyGroup(Long studyId, Long groupId, StudyGroupUpdateRequest request) {
        applyStudyGroupUpdate(studyId, groupId, request);

        // 조 이름 변경·조 삭제·조원 재배정 — 어느 분기로 빠져나가든 LinearSolve 명단이 달라진다.
        // 조기 반환이 여러 개라 본문을 분리하고 발행은 여기 한 곳에서만 한다.
        eventPublisher.publishEvent(new StudyProvisionRequestedEvent(studyId));
    }

    private void applyStudyGroupUpdate(Long studyId, Long groupId, StudyGroupUpdateRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        if (!study.isGroupStudy()) {
            throw new GeneralException(ErrorStatus.NOT_GROUP_STUDY);
        }

        StudyGroup studyGroup = studyGroupRepository
                .findById(groupId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_GROUP_NOT_FOUND));

        studyGroup.updateGroupName(request.groupName());

        if (request.linearSolveHandles() == null) {
            return;
        }

        studentRepository.findAllByStudyGroup(studyGroup).forEach(student -> student.updateStudentGroup(null));

        if (request.linearSolveHandles().isEmpty()) {
            studyGroupRepository.delete(studyGroup);
            return;
        }

        for (String linearSolveHandle : request.linearSolveHandles()) {
            Member member = memberRepository
                    .findByLinearSolveHandleIgnoreCase(linearSolveHandle)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

            Student student = studentRepository
                    .findByMemberAndStudy(member, study)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

            if (student.getStudyGroup() != null) {
                throw new GeneralException(ErrorStatus.HAS_STUDY_GROUP_ALREADY);
            }

            student.updateStudentGroup(studyGroup);
        }
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public void validateStudentHandle(Long studyId, HandleValidationRequest request) {
        Member member = memberRepository
                .findByLinearSolveHandleIgnoreCase(request.linearSolveHandle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        if (student.getStudyGroup() != null) {
            throw new GeneralException(ErrorStatus.HAS_STUDY_GROUP_ALREADY);
        }
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public void checkAssignmentStatus(Long studyId, Integer round) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        Assignment assignment = lecture.getAssignment();

        if (assignment == null) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_ASSIGNMENT_NOT_FOUND);
        }

        // V11 이전에 등록된 과제는 파싱된 ID 가 없다. 채점은 @Async 라 거기서 실패하면 강사에게 아무것도 돌아가지
        // 않으므로, 여기서 동기적으로 막아 "과제를 다시 등록하라"는 신호를 400 으로 준다.
        if (assignment.getRequiredAssignmentId() == null || assignment.getPracticeAssignmentId() == null) {
            throw new GeneralException(ErrorStatus.INVALID_ASSIGNMENT_URL);
        }

        studyAsyncService.fetchAndProcessAssignments(round, assignment, study);
    }
}
