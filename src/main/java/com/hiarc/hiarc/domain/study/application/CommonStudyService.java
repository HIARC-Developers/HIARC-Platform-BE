package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyDetailResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommonStudyService {

    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final SemesterUtil semesterUtil;
    private final MemberUtil memberUtil;

    @Transactional(readOnly = true)
    public List<PublicStudyResponse> getPublicStudy() {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        List<Student> userEnrollments = studentRepository.findByMemberId(memberId).stream()
                .filter(sm -> sm.getApplicationStatus() == ApplicationStatus.APPROVED)
                .toList();
        Set<Long> enrolledStudyIds = userEnrollments.stream()
                .map(studyMember -> studyMember.getStudy().getId())
                .collect(Collectors.toSet());
        List<Study> publicStudies = studyRepository.findPublicStudiesAsEntity();
        return publicStudies.stream()
                .map(study -> {
                    boolean isEnrolled = enrolledStudyIds.contains(study.getId());
                    return PublicStudyResponse.from(study, study.getInstructor(), isEnrolled);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public MyStudyResponse getMyStudyInfo(Boolean isCurrent) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Map<Long, Study> myStudiesMap = new LinkedHashMap<>();
        Map<Long, String> rolesMap = new HashMap<>();

        // 1. 학생으로 참여하는 스터디 조회
        studentRepository.findByMemberId(memberId).stream()
                .filter(s -> s.getApplicationStatus() == ApplicationStatus.APPROVED)
                .forEach(student -> {
                    Study study = student.getStudy();
                    myStudiesMap.put(study.getId(), study);
                    rolesMap.put(study.getId(), "STUDENT");
                });

        // 2. 강사로 참여하는 스터디 조회
        studyRepository.findByInstructorId(memberId).forEach(study -> {
            myStudiesMap.put(study.getId(), study);
            rolesMap.put(study.getId(), "INSTRUCTOR");
        });

        List<Study> studiesToFilter = new ArrayList<>(myStudiesMap.values());
        List<Study> filteredStudies;

        // 3. 쿼리 파라미터에 따라 필터링 (DB 접근 없이)
        if (isCurrent != null) {
            Semester currentSemester = semesterUtil
                    .getCurrentSemester()
                    .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

            if (isCurrent) {
                filteredStudies = studiesToFilter.stream()
                        .filter(s -> s.getSemester().getId().equals(currentSemester.getId()))
                        .toList();
            } else {
                filteredStudies = studiesToFilter.stream()
                        .filter(s -> !s.getSemester().getId().equals(currentSemester.getId()))
                        .toList();
            }
        } else {
            filteredStudies = studiesToFilter;
        }

        // 4. DTO로 변환
        List<MyStudyResponse.MyStudyDto> resultDtos = filteredStudies.stream()
                .map(study -> MyStudyResponse.MyStudyDto.of(study, rolesMap.get(study.getId())))
                .toList();

        return new MyStudyResponse(resultDtos);
    }

    @Transactional(readOnly = true)
    public StudyDetailResponse getStudyDetail(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        return StudyDetailResponse.from(study);
    }

    @Transactional
    public void applyToStudy(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        if (!study.getRecruitment().isRecruitingNow()) {
            throw new GeneralException(ErrorStatus.STUDY_NOT_RECRUITING);
        }

        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() == MemberRole.GUEST || member.getMemberRole() == MemberRole.ASSOCIATE) {
            throw new GeneralException(ErrorStatus.STUDY_NOT_MEMBER);
        }

        if (studentRepository.findByMemberAndStudy(member, study).isPresent()) {
            throw new GeneralException(ErrorStatus.STUDY_APPLICATION_NOT_ALLOWED);
        }

        Student.createStudent(member, study);
    }

    @Transactional(readOnly = true)
    public Page<AllStudyResponse> getAllStudies(Long semesterId, String studyName, Pageable pageable) {
        return studyRepository.findAllWithInstructor(semesterId, studyName, pageable);
    }
}
