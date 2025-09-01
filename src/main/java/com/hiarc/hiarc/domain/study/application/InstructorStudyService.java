package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.announcement.application.AdminAnnounceService;
import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyGroupRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.*;
import com.hiarc.hiarc.domain.study.dto.StudyGroupDto;
import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import com.hiarc.hiarc.domain.study.dto.request.*;
import com.hiarc.hiarc.domain.study.dto.response.*;
import com.hiarc.hiarc.domain.study.dto.response.RoundStatusDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.crawling.LambdaService;
import com.hiarc.hiarc.global.crawling.dto.BojSubmissionDto;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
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
    private final AdminAnnounceService adminAnnounceService;
    private final AnnouncementRepository announcementRepository;
    private final LambdaService lambdaService;
    private final StudyGroupRepository studyGroupRepository;
    private final BojCrawlingService bojCrawlingService;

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

        // Todo: totalRound쪽 수정 필요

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
                            member.getBojHandle(),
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

        Assignment assignment = Assignment.create(
                request.requiredProblemUrl(), request.practiceProblemUrl(), request.minProblemCount());

        lecture.updateAssignment(assignment);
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
    public PresignedUrlResponse generatePresignedUrl(Long studyId, String contentType) {
        // 스터디 강사 권한 검증
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        memberUtil.validateStudyAdmin(author, study);

        return adminAnnounceService.getPresignedUrl(contentType);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AdminAnnouncementSimpleResponse createAnnouncement(Long studyId, AnnouncementCreateRequest request) {
        // 스터디 강사 권한 검증
        validateStudyAdminOrInstructor(studyId);

        // announcementType이 Study인 경우만 허용
        if (request.announcementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        // Todo: studyId를 프론트에서 두번 받는 문제가 있음.
        // request에 studyId 설정
        AnnouncementCreateRequest requestWithStudyId = new AnnouncementCreateRequest(
                request.title(),
                request.place(),
                request.scheduleStartAt(),
                request.scheduleEndAt(),
                request.content(),
                request.announcementType(),
                request.applicationUrl(),
                request.applicationStartAt(),
                request.applicationEndAt(),
                request.isPublic(),
                studyId, // studyId 설정
                request.lectureRound(),
                request.imageKeys(),
                request.attachmentUrls());

        return adminAnnounceService.createAnnouncement(requestWithStudyId);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AdminAnnouncementSimpleResponse updateAnnouncement(
            Long studyId, Long announcementId, AnnouncementUpdateRequest request) {
        // 스터디 강사 권한 검증
        validateStudyAdminOrInstructor(studyId);

        // announcementType이 Study인 경우만 허용
        if (request.announcementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        // Todo: studyId를 프론트에서 두번 받는 문제가 있음.
        // request에 studyId 설정
        AnnouncementUpdateRequest requestWithStudyId = new AnnouncementUpdateRequest(
                request.title(),
                request.place(),
                request.scheduleStartAt(),
                request.scheduleEndAt(),
                request.content(),
                request.announcementType(),
                request.applicationUrl(),
                request.applicationStartAt(),
                request.applicationEndAt(),
                request.isPublic(),
                studyId, // studyId 설정
                request.lectureRound(),
                request.imageKeys(),
                request.attachmentUrls());

        return adminAnnounceService.updateAnnouncement(announcementId, requestWithStudyId);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void deleteAnnouncement(Long studyId, Long announcementId) {
        // 스터디 강사 권한 검증
        validateStudyAdminOrInstructor(studyId);

        // 기존 공지가 해당 스터디에 속하는지 확인
        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
        if (!studyId.equals(announcement.getStudy().getId())) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        // 기존 공지의 타입이 Study인지 확인
        if (!announcement.isStudyAnnouncement()) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        adminAnnounceService.deleteAnnouncement(announcementId);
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
    }

    private void validateStudyAdminOrInstructor(Long studyId) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // memberUtil의 기존 검증 로직을 그대로 활용
        memberUtil.validateStudyAdmin(author, study);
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

        for (String bojHandle : request.bojHandles()) {
            Member member = memberRepository
                    .findByBojHandle(bojHandle)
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
    @Transactional
    public void updateStudyGroup(Long studyId, Long groupId, StudyGroupUpdateRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        if (!study.isGroupStudy()) {
            throw new GeneralException(ErrorStatus.NOT_GROUP_STUDY);
        }

        StudyGroup studyGroup = studyGroupRepository
                .findById(groupId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_GROUP_NOT_FOUND));

        studyGroup.updateGroupName(request.groupName());

        if (request.bojHandles() == null) {
            return;
        }

        studentRepository.findAllByStudyGroup(studyGroup).forEach(student -> student.updateStudentGroup(null));

        if (request.bojHandles().isEmpty()) {
            studyGroupRepository.delete(studyGroup);
            return;
        }

        for (String bojHandle : request.bojHandles()) {
            Member member = memberRepository
                    .findByBojHandle(bojHandle)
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
    public void validateStudentHandle(Long studyId, BojHandleValidationRequest request) {
        Member member = memberRepository
                .findByBojHandle(request.bojHandle())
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
    public BojAssignmentCheckResponse checkBojAssignmentStatus(Long studyId, Long memberId, Integer round) {
        // 1. 데이터 조회
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        Member member = student.getMember();
        if (member.getBojHandle() == null || member.getBojHandle().isBlank()) {
            throw new GeneralException(ErrorStatus.BOJ_HANDLE_NOT_FOUND);
        }

        Lecture lecture = lectureRepository
                .findByStudyIdAndRound(studyId, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        Assignment assignment = lecture.getAssignment();
        if (assignment == null) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_ASSIGNMENT_NOT_FOUND);
        }

        // [추가] 과제 마감 시간 조회 (Lecture 또는 Assignment 엔티티에 deadline 필드 필요)
        LocalDateTime deadline = lecture.getAssignment().getDeadline();
        if (deadline == null) {
            throw new GeneralException(ErrorStatus.ASSIGNMENT_DEADLINE_NOT_SET);
        }

        // [수정] 필수 문제와 연습 문제 URL을 각각 가져옵니다.
        String requiredUrl = assignment.getRequiredProblemUrl();
        String practiceUrl = assignment.getPracticeProblemUrl();
        int minPracticeCount = assignment.getMinProblemCount();

        // 2. [필수 문제] 해결 여부 체크
        // 2-1. 필수 문제 목록 크롤링
        List<Integer> requiredProblems = lambdaService.crawlBojProblemList(requiredUrl);
        // 2-2. 필수 문제 채점 현황 크롤링
        String requiredStatusUrl = convertToStatusUrl(requiredUrl);
        List<BojSubmissionDto> requiredSubmissions = lambdaService.crawlBojSubmissions(requiredStatusUrl);
        // 2-3. 학생이 푼 필수 문제 목록 필터링
        Set<Integer> solvedRequiredProblems = requiredSubmissions.stream()
                .filter(s -> s.bojHandle().equals(member.getBojHandle()))
                .filter(s -> s.timestamp().isBefore(deadline))
                .map(BojSubmissionDto::problemId)
                .collect(Collectors.toSet());

        // 2-4. 모든 필수 문제를 풀었는지 최종 확인
        boolean allRequiredSolved = solvedRequiredProblems.containsAll(requiredProblems);
        Map<Integer, Boolean> requiredProblemsStatus = new LinkedHashMap<>();
        requiredProblems.forEach(p -> requiredProblemsStatus.put(p, solvedRequiredProblems.contains(p)));

        // 3. [연습 문제] 해결 여부 체크
        // 3-1. 연습 문제 채점 현황 크롤링
        String practiceStatusUrl = convertToStatusUrl(practiceUrl);
        List<BojSubmissionDto> practiceSubmissions = lambdaService.crawlBojSubmissions(practiceStatusUrl);
        // 3-2. 학생이 푼 연습 문제 개수 카운트
        long solvedPracticeCount = practiceSubmissions.stream()
                .filter(s -> s.bojHandle().equals(member.getBojHandle()))
                .filter(s -> s.timestamp().isBefore(deadline))
                .map(BojSubmissionDto::problemId)
                .distinct()
                .count();

        boolean practiceConditionSatisfied = solvedPracticeCount >= minPracticeCount;

        // 4. 최종 결과 조합 및 반환
        boolean isTaskDone = allRequiredSolved && practiceConditionSatisfied;

        return BojAssignmentCheckResponse.builder()
                .bojHandle(member.getBojHandle())
                .requiredProblemsStatus(requiredProblemsStatus)
                .solvedPracticeProblemCount((int) solvedPracticeCount)
                .minPracticeProblemCount(minPracticeCount)
                .allRequiredProblemsSolved(allRequiredSolved)
                .practiceProblemsConditionSatisfied(practiceConditionSatisfied)
                .isTaskDone(isTaskDone)
                .build();
    }

    // [추가] BOJ 연습 URL을 채점 현황 URL로 변환하는 헬퍼 메소드
    private String convertToStatusUrl(String practiceUrl) {
        // 예시 URL: https://www.acmicpc.net/group/practice/view/19040/5
        try {
            String[] parts = practiceUrl.split("/");
            String groupId = parts[parts.length - 2];
            String practiceId = parts[parts.length - 1];
            return String.format("https://www.acmicpc.net/status?group_id=%s&practice_id=%s", groupId, practiceId);
        } catch (Exception e) {
            throw new GeneralException(ErrorStatus.INVALID_BOJ_PRACTICE_URL);
        }
    }
}
