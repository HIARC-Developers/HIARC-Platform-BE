package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import com.hiarc.hiarc.domain.study.dto.response.MyStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyDetailResponse;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommonStudyService {

    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final SemesterUtil semesterUtil;

    @Transactional(readOnly = true)
    public List<PublicStudyResponse> getPublicStudy() {
        Semester currentSemester =
                semesterUtil.getCurrentSemester().orElseThrow(() -> new RuntimeException("Semester Not Found"));
        List<Study> publicStudies = studyRepository.findBySemesterAndActiveStatusIn(
                currentSemester,
                List.of(ActiveStatus.PRE_OPEN, ActiveStatus.RECRUITING, ActiveStatus.IN_PROGRESS, ActiveStatus.CLOSED));
        List<PublicStudyResponse> response = new ArrayList<>();
        for (Study study : publicStudies) {
            Member instructor = studyMemberRepository
                    .findByStudyAndStudyRole(study, StudyRole.INSTRUCTOR)
                    .map(StudyMember::getMember)
                    .orElseThrow(() -> new RuntimeException("Study Member Not Found"));
            response.add(PublicStudyResponse.from(study, instructor));
        }
        return response;
    }

    @Transactional(readOnly = true)
    public MyStudyInfoResponse getMyStudyInfo() {
        Long memberId = getCurrentMemberId();
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new RuntimeException("Member not found"));

        List<StudyMember> studyMembers =
                studyMemberRepository.findByMemberAndApplicationStatus(member, ApplicationStatus.APPROVED);

        List<Study> currentStudies = new ArrayList<>();
        List<Study> pastStudies = new ArrayList<>();

        Semester currentSemester =
                semesterUtil.getCurrentSemester().orElseThrow(() -> new RuntimeException("Semester Not Found"));

        for (StudyMember studyMember : studyMembers) {
            Study study = studyMember.getStudy();
            if (study.getSemester().getId().equals(currentSemester.getId())) {
                currentStudies.add(study);
            } else {
                pastStudies.add(study);
            }
        }

        return MyStudyInfoResponse.from(currentStudies, pastStudies);
    }

    // TODO: 관리자 아니어도 지난 학기 스터디 상세정보 조회 가능한가?
    // TODO: 요일 여러개 받기, 관리자 여러개 받기, 참여 인원 최적화
    // TODO: 진행 언어 추가
    @Transactional(readOnly = true)
    public StudyDetailResponse getStudyDetail(Long studyId) {
        Study study = studyRepository.findById(studyId).orElseThrow(() -> new RuntimeException("Study not found"));
        Member instructor = studyMemberRepository
                .findByStudyAndStudyRole(study, StudyRole.INSTRUCTOR)
                .map(StudyMember::getMember)
                .orElseThrow(() -> new RuntimeException("Study Member Not Found"));
        return StudyDetailResponse.from(study, instructor);
    }

    @Transactional
    public void applyToStudy(Long studyId) {
        Study study = studyRepository.findById(studyId).orElseThrow(() -> new RuntimeException("Study not found"));

        if (!study.getRecruitment().isRecruitingNow()) {
            throw new RuntimeException("스터디 모집 진행 중이 아닙니다.");
        }

        Long memberId = getCurrentMemberId();
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new RuntimeException("Member not found"));

        if (member.getMemberRole() == MemberRole.GUEST || member.getMemberRole() == MemberRole.ASSOCIATE) {
            throw new RuntimeException("학회원이 아닙니다.");
        }

        if (studyMemberRepository.findByMemberAndStudy(member, study).isPresent()) {
            throw new RuntimeException("스터디장이거나, 스터디에 신청한 이력이 있어 신청 불가합니다.");
        }

        StudyMember.createStudyMember(member, study);
    }

    private Long getCurrentMemberId() {
        return Long.valueOf(
                SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
