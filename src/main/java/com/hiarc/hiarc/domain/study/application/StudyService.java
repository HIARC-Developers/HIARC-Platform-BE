package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.StudyAnnouncementRepository;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyAnnouncement;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import com.hiarc.hiarc.domain.study.dto.request.AssignMentorRequest;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyNoticeRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.AttendanceStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.HomeworkStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyMemberListResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StudyService {

    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final MemberRepository memberRepository;
    private final SemesterRepository semesterRepository;
    private final StudyAnnouncementRepository studyAnnouncementRepository;

    @PreAuthorize("hasRole('ADMIN')")
    public List<AllStudyResponse> getAllStudies() {
        return studyRepository.findAllWithInstructor().stream()
                .map(study -> {
                    String instructorName = study.getStudyMembers().stream()
                            .filter(sm -> sm.getStudyRole() == StudyRole.INSTRUCTOR)
                            .map(sm -> sm.getMember().getName())
                            .findFirst()
                            .orElse("N/A");
                    return AllStudyResponse.of(study, instructorName);
                })
                .toList();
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
                .timeRange(request.getTimeRange())
                .dayOfWeek(request.getDayOfWeek())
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

        StudyMember studyMember = StudyMember.builder()
                .study(study)
                .member(member)
                .studyRole(StudyRole.INSTRUCTOR)
                .build();

        studyMemberRepository.save(studyMember);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void setStudyVisible(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        study.setStudyStatus(ActiveStatus.PRE_OPEN);
    }

    @PreAuthorize("hasRole('ADMIN') or @studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public List<StudyMemberListResponse> getStudyMembers(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        return studyMemberRepository.findAllByStudy(study).stream()
                .map(studyMember -> StudyMemberListResponse.of(studyMember.getMember()))
                .toList();
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public void recruitStudyMembers(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        study.getRecruitment().withRecruiting(true);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public void createStudyNotice(Long studyId, CreateStudyNoticeRequest request) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        StudyAnnouncement announcement = StudyAnnouncement.builder()
                .study(study)
                .title(request.getTitle())
                .content(request.getContent())
                .build();

        studyAnnouncementRepository.save(announcement);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public List<AttendanceStatusResponse> getAttendanceStatus(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        return studyMemberRepository.findAllByStudy(study).stream()
                .map(studyMember -> {
                    int presentCount = studyMember.getAttendance().getPresentCount();
                    int totalCount = study.getTotalRound();
                    return AttendanceStatusResponse.of(studyMember.getMember(), presentCount, totalCount);
                })
                .toList();
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public void checkAttendance(Long studyId, CheckAttendanceRequest request) {
        StudyMember studyMember = studyMemberRepository
                .findByStudyIdAndMemberId(studyId, request.getMemberId())
                .orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_MEMBER_NOT_FOUND));

        if (studyMember.getStudyRole() != StudyRole.STUDENT) {
            throw new GeneralException(ErrorStatus.INVALID_REQUEST, "강사는 출석 체크 대상이 아닙니다.");
        }

        studyMember.setAttendance(studyMember.getAttendance().updateStatus(request.getWeek(), request.getStatus()));
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(authentication, #studyId)")
    public List<HomeworkStatusResponse> getHomeworkStatus(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        return studyMemberRepository.findAllByStudy(study).stream()
                .map(studyMember -> {
                    int completedCount = studyMember.getAssignment().getCompletedCount();
                    int totalCount = study.getTotalRound();
                    return HomeworkStatusResponse.of(studyMember.getMember(), completedCount, totalCount);
                })
                .toList();
    }

    public List<StudyMemberDto> findStudyMembersByStudyId(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        List<StudyMember> studyMembers = studyMemberRepository.findAllByStudy(study);

        return studyMembers.stream()
                .map(studyMember -> {
                    List<Boolean> attendances = studyMember.getAttendance().getStatus().entrySet().stream()
                            .sorted(Map.Entry.comparingByKey())
                            .map(Map.Entry::getValue)
                            .collect(Collectors.toList());

                    List<Boolean> assignments = studyMember.getAssignment().getStatus().entrySet().stream()
                            .sorted(Map.Entry.comparingByKey())
                            .map(Map.Entry::getValue)
                            .collect(Collectors.toList());

                    return StudyMemberDto.builder()
                            .memberName(studyMember.getMember().getName())
                            .bojHandle(studyMember.getMember().getBojHandle())
                            .studentId(studyMember.getMember().getStudentId())
                            .phoneAddress(studyMember.getMember().getPhoneAddress())
                            .email(studyMember.getMember().getEmail())
                            .department(studyMember.getMember().getDepartment())
                            .attendances(attendances)
                            .attendanceCount(studyMember.getAttendance().getPresentCount())
                            .assignments(assignments)
                            .assignmentCount(studyMember.getAssignment().getCompletedCount())
                            .build();
                })
                .collect(Collectors.toList());
    }
}
