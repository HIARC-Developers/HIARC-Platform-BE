package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.study.dao.AssignmentRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyAnnouncementRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyAnnouncement;
import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import com.hiarc.hiarc.domain.study.dto.request.*;
import com.hiarc.hiarc.domain.study.dto.response.*;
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
    private final MemberUtil memberUtil;
    private final AssignmentRepository assignmentRepository;
    private final CacheManager cacheManager;

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public void recruitStudyMembers(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        study.getRecruitment().withRecruiting(true);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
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
    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public List<StudentStatusSimpleResponse> getStudentsStatus(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        return studentRepository.findAllByStudy(study).stream()
                .map(student -> StudentStatusSimpleResponse.from(
                        student, study.getTotalRound())) // StudentStatusSimpleResponse 사용
                .collect(Collectors.toList());
    }

    // 특정 스터디원의 출결/과제 현황 개별 조회 (상세용 DTO 반환)
    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public StudentStatusDetailResponse getStudentStatus(Long studyId, Long memberId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        return StudentStatusDetailResponse.from(student, study); // StudentStatusDetailResponse 사용
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public void checkAttendance(Long studyId, CheckAttendanceRequest request) {
        Student student = studentRepository
                .findByStudyIdAndMemberId(studyId, request.memberId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        student.checkAttendance(request.week(), request.status());
    }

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

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication,#studyId)")
    @Transactional
    public void updateStudyIntroduction(Long studyId, UpdateIntroductionRequest request) {
        Long memberId = memberUtil
                .getCurrentMemberId()
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN)); // 현재 스터디장 ID
        Study study = studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN)); // 본인 스터디가 아니면 예외

        study.updateInfo(
                study.getName(),
                study.getLang(),
                request.introduction(),
                study.getTotalRound(),
                study.getDifficulty()); // setter나 별도 메서드로 수정
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication,#studyId)")
    @Transactional
    public void createOrUpdateAssignment(Long studyId, Integer week, CreateAssignmentRequest request) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        // 1. 스터디를 찾고, 현재 사용자가 해당 스터디의 강사인지 확인합니다.
        Study study = studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        // 2. 해당 주차(week)에 대한 과제(Assignment) 엔티티를 찾거나 새로 생성합니다.
        // (이 부분은 실제 과제 도메인 모델에 따라 구현 방식이 달라질 수 있습니다.)
        Assignment assignment = assignmentRepository
                .findByStudyAndWeek(study, week)
                .orElse(Assignment.create(
                        week,
                        request.requiredProblemUrl(),
                        request.practiceProblemUrl(),
                        request.minProblemCount(),
                        study));

        // 3. 요청 DTO의 내용으로 과제 정보를 업데이트합니다.
        assignment.updateDetails(request.requiredProblemUrl(), request.practiceProblemUrl(), request.minProblemCount());

        // 4. 과제 정보를 저장합니다. (새로 생성된 경우 persist, 기존 경우 merge)
        assignmentRepository.save(assignment);
    }

    // Todo: caffeine 캐싱에서 redis 캐싱으로 바꾸기
    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication,#studyId)")
    @Transactional
    public String generateAttendanceCode(Long studyId, Integer week) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        // 1. 현재 사용자가 해당 스터디의 강사인지 확인
        studyRepository
                .findByIdAndInstructorId(studyId, memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        // 2. 6자리 랜덤 번호 생성
        String code = String.format("%06d", new Random().nextInt(1_000_000));

        // 3. Redis에 "attendance:code:{studyId}:{week}"와 같은 키로 3분간 저장
        String cacheKey = studyId + ":" + week;
        cacheManager.getCache("attendanceCodes").put(cacheKey, code);

        return code;
    }
}
