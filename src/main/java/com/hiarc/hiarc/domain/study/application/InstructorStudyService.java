package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.announcement.application.AdminAnnounceService;
import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyAnnouncementRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyAnnouncement;
import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import com.hiarc.hiarc.domain.study.dto.request.*;
import com.hiarc.hiarc.domain.study.dto.response.*;
import com.hiarc.hiarc.domain.study.dto.response.RoundStatusDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
    private final StudyAnnouncementRepository studyAnnouncementRepository;
    private final LectureRepository lectureRepository;
    private final MemberUtil memberUtil;
    private final AdminAnnounceService adminAnnounceService;
    private final AnnouncementRepository announcementRepository;

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void createStudyNotice(Long studyId, CreateStudyNoticeRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        StudyAnnouncement announcement = StudyAnnouncement.builder()
                .study(study)
                .title(request.title())
                .content(request.content())
                .build();

        studyAnnouncementRepository.save(announcement);
    }

    // 모든 스터디원의 출결/과제 현황 목록 조회 (목록용 DTO 반환)
    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public List<StudentStatusSimpleResponse> getStudentsStatus(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        return studentRepository.findAllByStudy(study).stream()
                .map(student -> StudentStatusSimpleResponse.from(
                        student, study.getTotalRound())) // StudentStatusSimpleResponse 사용
                .collect(Collectors.toList());
    }

    // 특정 스터디원의 출결/과제 현황 개별 조회 (상세용 DTO 반환)
    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public StudentStatusDetailResponse getStudentStatus(Long studyId, Long memberId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        return StudentStatusDetailResponse.from(student, study); // StudentStatusDetailResponse 사용
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void checkAttendance(Long studyId, CheckAttendanceRequest request) {
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, request.memberId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        student.checkAttendance(request.round(), request.status());
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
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
        // 1. 해당 스터디와 승인된 학생들 조회
        List<Student> students =
                studentRepository.findByStudyIdAndApplicationStatus(studyId, ApplicationStatus.APPROVED);

        // 2. 스터디의 총 라운드 수 계산 (실제 Lecture 엔티티 수 기준)
        int totalRounds = lectureRepository.countByStudyId(studyId);

        return students.stream()
                .map(student -> {
                    Member member = student.getMember();

                    // 3. WeeklyStatus에서 직접 출석 현황 추출
                    List<Boolean> attendances = student.getAttendance() != null
                            ? student.getAttendance().getStatusAsList(totalRounds)
                            : createEmptyStatusList(totalRounds);

                    // 4. WeeklyStatus에서 직접 과제 현황 추출
                    List<Boolean> assignments = student.getAssignment() != null
                            ? student.getAssignment().getStatusAsList(totalRounds)
                            : createEmptyStatusList(totalRounds);

                    // 5. 통계는 WeeklyStatus의 getActiveCount() 활용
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
                            attendances,
                            attendanceCount,
                            assignments,
                            assignmentCount);
                })
                .collect(Collectors.toList());
    }

    private List<Boolean> createEmptyStatusList(int totalRounds) {
        return new ArrayList<>(Collections.nCopies(totalRounds, false));
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void updateStudyIntroduction(Long studyId, UpdateIntroductionRequest request) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        Study study = studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        study.updateIntroduction(request.introduction());
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void createOrUpdateAssignment(Long studyId, Integer round, CreateAssignmentRequest request) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        Study study = studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        // Lecture를 찾아서 Assignment를 업데이트
        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_ASSIGNED));

        Assignment assignment = Assignment.create(
                request.requiredProblemUrl(), request.practiceProblemUrl(), request.minProblemCount());

        lecture.updateAssignment(assignment);
        lectureRepository.save(lecture);
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AttendanceCodeResponse generateAttendanceCode(Long studyId, Integer round) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        Study study = studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        lecture.startAttendance();

        return new AttendanceCodeResponse(lecture.getAttendanceCode());
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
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

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AdminAnnouncementSimpleResponse createAnnouncement(Long studyId, AnnouncementCreateUpdateRequest request) {
        // 스터디 강사 권한 검증
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        memberUtil.validateStudyAdmin(author, study);

        // announcementType이 Lecture, Study인 경우만 허용
        if (request.announcementType() != AnnouncementType.LECTURE
                && request.announcementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        // request에 studyId 설정
        AnnouncementCreateUpdateRequest requestWithStudyId = new AnnouncementCreateUpdateRequest(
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

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AdminAnnouncementSimpleResponse updateAnnouncement(
            Long studyId, Long announcementId, AnnouncementCreateUpdateRequest request) {
        // 스터디 강사 권한 검증
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        memberUtil.validateStudyAdmin(author, study);

        // announcementType이 Lecture, Study인 경우만 허용
        if (request.announcementType() != AnnouncementType.LECTURE
                && request.announcementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        // request에 studyId 설정
        AnnouncementCreateUpdateRequest requestWithStudyId = new AnnouncementCreateUpdateRequest(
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

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void deleteAnnouncement(Long studyId, Long announcementId) {
        // 스터디 강사 권한 검증
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        memberUtil.validateStudyAdmin(author, study);

        // 기존 공지가 해당 스터디에 속하는지 확인
        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
        if (!studyId.equals(announcement.getStudy().getId())) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        // 기존 공지의 타입이 Lecture, Study인지 확인
        if (announcement.getAnnouncementType() != AnnouncementType.LECTURE
                && announcement.getAnnouncementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        adminAnnounceService.deleteAnnouncement(announcementId);
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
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
}
