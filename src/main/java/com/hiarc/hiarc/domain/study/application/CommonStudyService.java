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
import com.hiarc.hiarc.domain.study.dto.response.MyStudyDetailResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyDetailResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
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
                memberUtil.getCurrentMemberId().orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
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
    public MyStudyResponse getMyStudyInfo(String semesterFilter) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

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
        if (semesterFilter != null && !semesterFilter.isBlank()) {
            Semester currentSemester = semesterUtil
                    .getCurrentSemester()
                    .orElseThrow(() -> new NotFoundException(ErrorStatus.SEMESTER_NOT_FOUND));

            if ("current".equalsIgnoreCase(semesterFilter)) {
                filteredStudies = studiesToFilter.stream()
                        .filter(s -> s.getSemester().getId().equals(currentSemester.getId()))
                        .toList();
            } else if ("past".equalsIgnoreCase(semesterFilter)) {
                filteredStudies = studiesToFilter.stream()
                        .filter(s -> !s.getSemester().getId().equals(currentSemester.getId()))
                        .toList();
            } else {
                filteredStudies = studiesToFilter;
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
    public MyStudyDetailResponse getMyStudyDetail(Long studyId) {
        // 1. 현재 사용자 정보와 스터디 정보 조회
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        // 2. 스터디 참여 정보(Student) 조회 -> WeeklyStatus를 가져오기 위함
        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.STUDENT_NOT_FOUND)); // 스터디에 참여하지 않은 경우 예외 처리

        // 3. 나의 스터디 역할(Role) 확인
        String myRole;
        if (study.getInstructor().getId().equals(memberId)) {
            myRole = "INSTRUCTOR";
        } else {
            // student 엔티티에 역할 정보가 있다면 그 값을 사용합니다. (예: student.getStudyRole().name())
            myRole = "STUDENT"; // 또는 student.getStudyRole().name()
        }

        // 4. 최종 DTO로 변환하여 반환
        // ✨ WeeklyStatus 객체를 DTO 생성자에 그대로 전달합니다.
        return MyStudyDetailResponse.of(
                study,
                myRole,
                student.getAttendance().getStatusAsList(15),
                student.getAssignment().getStatusAsList(15));
    }

    @Transactional(readOnly = true)
    public StudyDetailResponse getStudyDetail(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));
        return StudyDetailResponse.from(study);
    }

    @Transactional
    public void applyToStudy(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));

        if (!study.getRecruitment().isRecruitingNow()) {
            throw new RuntimeException("스터디 모집 진행 중이 아닙니다.");
        }

        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() == MemberRole.GUEST || member.getMemberRole() == MemberRole.ASSOCIATE) {
            throw new RuntimeException("학회원이 아닙니다.");
        }

        if (studentRepository.findByMemberAndStudy(member, study).isPresent()) {
            throw new RuntimeException("스터디장이거나, 스터디에 신청한 이력이 있어 신청 불가합니다.");
        }

        Student.createStudyMember(member, study);
    }
}
