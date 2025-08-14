package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
// AssignmentRepository import 제거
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
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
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
    // AssignmentRepository 필드 제거
    private final CacheManager cacheManager;

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void recruitStudyMembers(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        study.getRecruitment().withRecruiting(true);
    }

<<<<<<< Updated upstream
    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
=======

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
>>>>>>> Stashed changes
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
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        List<Student> students = studentRepository.findAllByStudy(study);

        return students.stream()
                .map(studyMember -> {
                    // 수정된 부분: getStatusAsList() 메소드 호출
                    List<Boolean> attendances = studyMember.getAttendance().getStatusAsList(study.getTotalRound());

                    List<Boolean> assignments = studyMember
                            .getAssignment()
                            .getStatusAsList(study.getTotalRound()); // Assignment에도 동일한 메소드 추가 필요

                    return new StudyMemberDto(
                            studyMember.getMember().getName(),
                            studyMember.getMember().getBojHandle(),
                            studyMember.getMember().getStudentId(),
                            studyMember.getMember().getPhoneAddress(),
                            studyMember.getMember().getEmail(),
                            studyMember.getMember().getDepartment(),
                            attendances,
                            studyMember.getAttendance().getActiveCount(),
                            assignments,
                            studyMember.getAssignment().getActiveCount());
                })
                .collect(Collectors.toList());
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void updateStudyIntroduction(Long studyId, UpdateIntroductionRequest request) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        Study study = studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        study.updateInfo(
                study.getName(), study.getLang(), request.introduction(), study.getTotalRound(), study.getDifficulty());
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
    public String generateAttendanceCode(Long studyId, Integer round) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        String code = String.format("%06d", new Random().nextInt(1_000_000));
        String cacheKey = "attendance:code:" + studyId + ":" + round;
        cacheManager.getCache("attendanceCodes").put(cacheKey, code);

        return code;
    }
}
