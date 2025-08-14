package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
// AssignmentRepository import 제거
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyAnnouncementRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.request.AssignMentorRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AdminStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentDetailResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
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
    private final StudyAnnouncementRepository studyAnnouncementRepository;
    private final MemberUtil memberUtil;
    private final CacheManager cacheManager;

    @Transactional(readOnly = true)
    public void validateInstructorHandle(BojHandleValidationRequest request) {
        validateInstructorHandle(request.bojHandle());
    }

    @Transactional(readOnly = true)
    protected void validateInstructorHandle(String handle) {
        Member member = memberRepository
                .findByBojHandle(handle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() == MemberRole.GUEST || member.getMemberRole() == MemberRole.ASSOCIATE) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER);
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void createStudy(CreateStudyRequest request) {
        Semester semester = semesterRepository
                .findById(request.semesterId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        validateInstructorHandle(request.handle());

        Member instructor = memberRepository
                .findByBojHandle(request.handle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study = Study.builder()
                .name(request.name())
                .instructor(instructor)
                .semester(semester)
                .dateRange(new DateRange(request.startDate(), request.endDate()))
                .scheduledDay(null) // Todo: 구현 필요
                .startTime(request.startTime())
                .isOnline(request.isOnline())
                .lang(request.lang())
                .introduction(request.introduction())
                .recruitment(null) // Todo: 구현 필요
                .studyStatus(ActiveStatus.RECRUITING) // Todo: 구현 필요
                .difficulty(request.difficulty())
                .build();

        studyRepository.save(study);
    }

    public void assignMentor(Long studyId, AssignMentorRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        Member member = memberRepository
                .findById(request.memberId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Student student = Student.createStudent(member, study);

        study.addMember(student);
    }

    @Transactional(readOnly = true)
    public AdminStudyInfoResponse getStudyInfo(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        return AdminStudyInfoResponse.from(study);
    }

    public void setStudyVisible(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        if (study.getStudyStatus() == ActiveStatus.RECRUITING) {
            study.setStudyStatus(ActiveStatus.PRE_OPEN);
        } else {
            throw new GeneralException(ErrorStatus.INVALID_STATUS_CHANGE);
        }
    }

    @Transactional
    public void updateStudyByAdmin(Long studyId, UpdateStudyRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        study.updateInfo(
                request.startDate(),
                request.endDate(),
                request.daysOfWeek(),
                request.startTime(),
                request.isOnline(),
                request.lang(),
                request.introduction(),
                request.recruitmentStartAt(),
                request.recruitmentEndAt(),
                request.precaution(),
                request.difficulty());
    }

    @PreAuthorize("hasRole('ADMIN') || @studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public List<StudentDetailResponse> getStudyMembers(Long studyId) {
        // 1. 리포지토리에서 엔티티 리스트를 조회
        List<Student> students = studentRepository.findStudyMembersWithDetails(studyId);

        // 2. 서비스에서 DTO 리스트로 변환
        return students.stream()
                .map(StudentDetailResponse::fromEntity) // 메소드 참조로 깔끔하게 변환
                .collect(Collectors.toList());
    }
}
