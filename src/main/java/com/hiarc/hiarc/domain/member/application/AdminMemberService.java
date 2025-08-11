package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.AdminCreateRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminDeleteRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminUpdateRequest;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.AdminListResponse;
import com.hiarc.hiarc.domain.member.dto.response.InstructorListResponse;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminMemberService {

    private final SemesterMemberRepository semesterMemberRepository;
    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterUtil semesterUtil;

    @Transactional(readOnly = true)
    public Page<MemberSearchResponse> searchMembers(MemberSearchRequest request, Pageable pageable) {
        return semesterMemberRepository.search(request, pageable);
    }

    @Transactional
    public void withdrawMember(Long memberId) {
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 학회원(REGULAR)인 경우에만 탈퇴 처리
        if (member.getMemberRole() != MemberRole.REGULAR) {
            throw new GeneralException(ErrorStatus.INSUFFICIENT_PERMISSION);
        }

        // memberRole을 ASSOCIATE로 변경 (준회원으로 전환)
        member.updateMemberRole(MemberRole.ASSOCIATE);

        // semesterMember는 그대로 유지 (삭제하지 않음)
    }

    @Transactional(readOnly = true)
    public List<AdminListResponse> getAdminList(Long semesterId) {
        Semester semester = getSemester(semesterId);

        return semesterMemberRepository.findBySemesterId(semester.getId()).stream()
                .filter(sm -> sm.getMemberRole() == MemberRole.ADMIN)
                .map(sm -> new AdminListResponse(
                        sm.getMember().getId(),
                        sm.getMember().getName(),
                        sm.getMember().getBojHandle(),
                        sm.getAdminRole(),
                        sm.getAdminStartedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminRole> getAdminRoles() {
        return List.of(AdminRole.values());
    }

    @Transactional
    public void createAdmin(AdminCreateRequest request) {
        Semester semester = getSemester(request.semesterId());
        Member member = memberRepository
                .findByBojHandle(request.handle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        SemesterMember semesterMember = semesterMemberRepository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER));

        if (semesterMember.getMemberRole() == MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.ADMIN_ALREADY_EXISTS);
        }

        // SemesterMember 업데이트
        semesterMember.updateMemberRole(MemberRole.ADMIN);
        semesterMember.updateAdminRole(request.adminRole());

        // 현재 학기인 경우 Member도 업데이트
        if (isCurrentSemester(semester)) {
            member.updateMemberRole(MemberRole.ADMIN);
            member.updateAdminRole(request.adminRole());
        }
    }

    @Transactional
    public void updateAdmin(Long memberId, AdminUpdateRequest request) {
        Semester semester = getSemester(request.semesterId());
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        SemesterMember semesterMember = semesterMemberRepository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER));

        if (semesterMember.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.ADMIN_NOT_FOUND);
        }

        // adminStartedAt은 현재 이후일 수 없음
        if (request.adminRole() != null && semesterMember.getAdminStartedAt() != null) {
            if (semesterMember.getAdminStartedAt().isAfter(LocalDate.now())) {
                throw new GeneralException(ErrorStatus.ADMIN_START_DATE_INVALID);
            }
        }

        // SemesterMember 업데이트
        semesterMember.updateAdminRole(request.adminRole());

        // 현재 학기인 경우 Member도 업데이트
        if (isCurrentSemester(semester)) {
            member.updateAdminRole(request.adminRole());
        }
    }

    @Transactional
    public void deleteAdmin(Long memberId, AdminDeleteRequest request) {
        Semester semester = getSemester(request.semesterId());
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        SemesterMember semesterMember = semesterMemberRepository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER));

        if (semesterMember.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.ADMIN_NOT_FOUND);
        }

        // SemesterMember 업데이트
        semesterMember.updateMemberRole(MemberRole.REGULAR);
        semesterMember.updateAdminRole(AdminRole.NONE);

        // 현재 학기인 경우 Member도 업데이트
        if (isCurrentSemester(semester)) {
            member.updateMemberRole(MemberRole.REGULAR);
            member.updateAdminRole(AdminRole.NONE);
        }
    }

    @Transactional(readOnly = true)
    public List<InstructorListResponse> getInstructorList(Long semesterId) {
        Semester semester = getSemester(semesterId);

        return studyRepository.findBySemesterAndStudyStatusIn(semester, List.of()).stream()
                .filter(study -> study.getInstructor() != null)
                .map(study -> new InstructorListResponse(
                        study.getInstructor().getId(),
                        study.getInstructor().getName(),
                        study.getInstructor().getBojHandle(),
                        study.getId(),
                        study.getName()))
                .distinct()
                .toList();
    }

    private Semester getSemester(Long semesterId) {
        if (semesterId == null) {
            return semesterUtil
                    .getCurrentSemester()
                    .orElseThrow(() -> new GeneralException(ErrorStatus.CURRENT_SEMESTER_NOT_FOUND));
        }

        return semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
    }

    private boolean isCurrentSemester(Semester semester) {
        Optional<Semester> currentSemester = semesterUtil.getCurrentSemester();
        return currentSemester.isPresent() && currentSemester.get().getId().equals(semester.getId());
    }
}
