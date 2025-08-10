package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.AssignmentRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyAnnouncementRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.request.AssignMentorRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentDetailResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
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
    private final StudyAnnouncementRepository studyAnnouncementRepository;
    private final MemberUtil memberUtil;
    private final AssignmentRepository assignmentRepository;
    private final CacheManager cacheManager;

    @PreAuthorize("hasRole('ADMIN')")
    public Page<AllStudyResponse> getAllStudies(Pageable pageable) {
        return studyRepository.findAllWithInstructor(pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void createStudy(CreateStudyRequest request) {
        Semester semester = semesterRepository
                .findById(request.getSemesterId())
                .orElseThrow(() -> new NotFoundException(ErrorStatus.SEMESTER_NOT_FOUND));

        Study study = Study.builder()
                .name(request.getName())
                .introduction(request.getIntroduction())
                .totalRound(request.getTotalRound())
                .dateRange(request.getDateRange())
                .recruitment(request.getRecruitment())
                .semester(semester)
                .studyStatus(ActiveStatus.RECRUITING)
                .build();

        studyRepository.save(study);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void assignMentor(Long studyId, AssignMentorRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));
        Member member = memberRepository
                .findById(request.getMemberId())
                .orElseThrow(() ->
                        new com.hiarc.hiarc.global.common.exception.NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

        Student student = Student.builder().study(study).member(member).build();

        study.addMember(student);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void setStudyVisible(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        if (study.getStudyStatus() == ActiveStatus.RECRUITING) {
            study.setStudyStatus(ActiveStatus.PRE_OPEN);
        } else {
            throw new GeneralException(ErrorStatus.INVALID_STATUS_CHANGE);
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void updateStudyByAdmin(Long studyId, UpdateStudyRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        study.updateInfo(
                request.name(), request.lang(), request.introduction(), request.totalRound(), request.difficulty());
    }

    @PreAuthorize("hasRole('ADMIN') or @studyPermissionEvaluator.isInstructor(authentication, #studyId)")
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
