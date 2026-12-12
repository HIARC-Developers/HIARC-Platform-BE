package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.dto.request.AdminCreateRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminDeleteRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminUpdateRequest;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.AdminListResponse;
import com.hiarc.hiarc.domain.member.dto.response.InstructorListResponse;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberAdminRoleChangedEvent;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자용 회원·운영진 관리 서비스.
 *
 * <p>운영진 직책 변경은 {@code SemesterMemberV3}에만 기록하고, 연관 {@code Member}의 등급·직책은 {@link
 * SemesterMemberAdminRoleChangedEvent}를 발행해 member 모듈 핸들러가 {@code MemberRolePolicy}로 파생한다(최종 일관성). 발행은 대상
 * 학기가 <b>현재 학기</b>일 때만 한다 — 회원 등급은 현재 학기 기록에서만 파생되기 때문.
 */
@Service
@RequiredArgsConstructor
public class AdminMemberService {

    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final MemberV3Repository memberV3Repository;
    private final StudyRepository studyRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterQueryService semesterQueryService;
    private final ApplicationEventPublisher eventPublisher;
    private final SemesterMemberApprovalPublisher approvalPublisher;

    @Transactional(readOnly = true)
    public Page<MemberSearchResponse> searchMembers(MemberSearchRequest request, Pageable pageable) {
        return semesterMemberV3Repository.search(request, pageable);
    }

    @Transactional
    public void withdrawMember(Long memberId) {
        MemberV3 member = memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 학회원(REGULAR)인 경우에만 탈퇴 처리 — 대상 상태 문제라 400
        if (member.getMemberRole() != MemberRole.REGULAR) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        // memberRole을 ASSOCIATE로 변경 (준회원으로 전환)
        // MemberRolePolicy를 적용하지 않는다 — 탈퇴는 SemesterMemberV3(APPROVED 유지)와 의도적으로 어긋나는 명령이므로,
        // 파생 규칙을 적용하면 REGULAR로 되돌아가 탈퇴가 무효화된다.
        member.updateMemberRole(MemberRole.ASSOCIATE);

        // semesterMember는 그대로 유지 (삭제하지 않음)
    }

    @Transactional(readOnly = true)
    public List<AdminListResponse> getAdminList(Long semesterId) {
        Semester semester = getSemester(semesterId);

        return semesterMemberV3Repository.findBySemesterId(semester.getId()).stream()
                .filter(sm -> sm.getAdminRole() != AdminRole.NONE)
                .map(sm -> new AdminListResponse(
                        sm.getMember().getId(),
                        sm.getMember().getName(),
                        sm.getMember().getHandle(),
                        sm.getAdminRole(),
                        sm.getAdminStartedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminRole> getAdminRoles() {
        // AdminRole.NONE은 내부 로직 전용이므로 API에서 반환하지 않음
        return List.of(AdminRole.PRESIDENT, AdminRole.VICE_PRESIDENT, AdminRole.SECRETARY, AdminRole.STAFF);
    }

    @Transactional
    public void createAdmin(AdminCreateRequest request) {
        // 1. 존재하지 않는 Semester일 경우 -> 예외
        Semester semester = getSemester(request.semesterId());

        // 2. 존재하지 않는 Member일 경우 -> 예외
        MemberV3 member = memberV3Repository
                .findByHandleIgnoreCase(request.handle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 3. AdminRole.NONE은 내부 로직 전용이므로 API에서 사용할 수 없음
        if (request.adminRole() == AdminRole.NONE) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }

        // SemesterMemberV3 조회 (존재하지 않을 수 있음)
        Optional<SemesterMemberV3> semesterMemberOpt =
                semesterMemberV3Repository.findBySemesterAndMember(semester, member);

        if (isCurrentSemester(semester)) { // 요청 학기가 현재 학기라면
            if (semesterMemberOpt.isPresent()) { // SemesterMember가 존재할 경우
                SemesterMemberV3 semesterMember = semesterMemberOpt.get();

                // 이미 ADMIN 권한이 있는지 확인
                if (semesterMember.getAdminRole() != AdminRole.NONE) {
                    throw new GeneralException(ErrorStatus.ADMIN_ALREADY_EXISTS);
                }

                // 해당 SemesterMemberV3 갱신
                semesterMember.updateApplicationStatusOnly(ApplicationStatus.APPROVED);
                semesterMember.updateAdminRole(request.adminRole());

                // 해당 Member의 등급·직책은 핸들러가 MemberRolePolicy로 파생한다
                publishAdminRoleChanged(semesterMember, member);
                // 운영진 임명은 곧 학회원 승인이다. 승인 이벤트는 학기와 무관하게 발행한다
                approvalPublisher.publishIfApproved(semesterMember);

            } else { // SemesterMember가 존재하지 않을 경우
                SemesterMemberV3 created = semesterMemberV3Repository.save(
                        SemesterMemberV3.createAdminSemesterMember(semester, member, request.adminRole()));

                publishAdminRoleChanged(created, member);
                approvalPublisher.publishIfApproved(created);
            }
        } else { // 요청 학기가 미래 학기, 또는 과거 학기일 경우
            if (semesterMemberOpt.isPresent()) {
                // SemesterMember가 존재할 경우
                SemesterMemberV3 semesterMember = semesterMemberOpt.get();

                // 이미 ADMIN 권한이 있는지 확인
                if (semesterMember.getAdminRole() != AdminRole.NONE) {
                    throw new GeneralException(ErrorStatus.ADMIN_ALREADY_EXISTS);
                }

                // 해당 SemesterMemberV3 갱신
                semesterMember.updateApplicationStatusOnly(ApplicationStatus.APPROVED);
                semesterMember.updateAdminRole(request.adminRole());

                // 등급 파생은 현재 학기 기록에서만 하지만, 승인 이벤트는 학기와 무관하게 발행한다
                approvalPublisher.publishIfApproved(semesterMember);

            } else { // SemesterMember가 존재하지 않을 경우
                SemesterMemberV3 created = semesterMemberV3Repository.save(
                        SemesterMemberV3.createAdminSemesterMember(semester, member, request.adminRole()));

                // save 반환값을 써야 id 가 non-null 이다
                approvalPublisher.publishIfApproved(created);
            }
        }
    }

    @Transactional
    public void updateAdmin(Long memberId, AdminUpdateRequest request) {
        Semester semester = getSemester(request.semesterId());
        MemberV3 member = memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // AdminRole.NONE은 내부 로직 전용이므로 API에서 사용할 수 없음
        if (request.adminRole() == AdminRole.NONE) {
            throw new GeneralException(ErrorStatus.MEMBER_INFO_INVALID);
        }

        SemesterMemberV3 semesterMember = semesterMemberV3Repository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER));

        if (semesterMember.getAdminRole() == AdminRole.NONE) {
            throw new GeneralException(ErrorStatus.ADMIN_NOT_FOUND);
        }

        // adminStartedAt은 현재 이후일 수 없음
        if (request.adminRole() != null && semesterMember.getAdminStartedAt() != null) {
            if (semesterMember.getAdminStartedAt().isAfter(LocalDate.now())) {
                throw new GeneralException(ErrorStatus.ADMIN_START_DATE_INVALID);
            }
        }

        // SemesterMemberV3 업데이트
        semesterMember.updateAdminRole(request.adminRole());

        // 현재 학기인 경우 MemberV3 등급·직책 파생을 이벤트로 위임
        if (isCurrentSemester(semester)) {
            publishAdminRoleChanged(semesterMember, member);
        }
    }

    @Transactional
    public void deleteAdmin(Long memberId, AdminDeleteRequest request) {
        Semester semester = getSemester(request.semesterId());
        MemberV3 member = memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        SemesterMemberV3 semesterMember = semesterMemberV3Repository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER));

        if (semesterMember.getAdminRole() == AdminRole.NONE) {
            throw new GeneralException(ErrorStatus.ADMIN_NOT_FOUND);
        }

        // SemesterMemberV3 업데이트
        semesterMember.updateAdminRole(AdminRole.NONE);

        // 현재 학기인 경우 MemberV3 등급·직책 파생을 이벤트로 위임
        // (기존에는 REGULAR를 하드코딩했으나, 정책은 APPROVED가 아닌 신청 상태에 대해 ASSOCIATE를 반환한다)
        if (isCurrentSemester(semester)) {
            publishAdminRoleChanged(semesterMember, member);
        }
    }

    @Transactional(readOnly = true)
    public List<InstructorListResponse> getInstructorList(Long semesterId) {
        Semester semester = getSemester(semesterId);

        // 전환 전 스터디는 구 강사로 보여 주고 회원 번호는 비운다.
        return studyRepository.findBySemester(semester).stream()
                .filter(study -> study.getInstructor() != null || study.getLegacyInstructor() != null)
                .map(study -> {
                    MemberDisplay instructor = study.displayInstructor();
                    return new InstructorListResponse(
                            instructor.memberId(),
                            instructor.name(),
                            instructor.handle(),
                            study.getId(),
                            study.getName());
                })
                .distinct()
                .toList();
    }

    @Transactional(readOnly = true)
    public void validateAdminHandle(HandleValidationRequest request) {
        memberV3Repository
                .findByHandleIgnoreCase(request.handle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private Semester getSemester(Long semesterId) {
        if (semesterId == null) {
            return semesterQueryService
                    .getCurrentSemester()
                    .orElseThrow(() -> new GeneralException(ErrorStatus.CURRENT_SEMESTER_NOT_FOUND));
        }

        return semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
    }

    /**
     * 운영진 직책 변경 사실을 발행한다 — 연관 {@code Member}의 등급·직책은 핸들러가 파생한다.
     *
     * <p>발행 트랜잭션 안에서 호출해야 레지스트리에 영속화된다. 호출부에서 dirty checking으로만 갱신한 {@code SemesterMemberV3}도 핸들러는 커밋
     * 이후 별도 트랜잭션에서 재조회하므로 최신 값을 읽는다.
     */
    private void publishAdminRoleChanged(SemesterMemberV3 semesterMember, MemberV3 member) {
        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(semesterMember.getId(), member.getId()));
    }

    private boolean isCurrentSemester(Semester semester) {
        Optional<Semester> currentSemester = semesterQueryService.getCurrentSemester();
        return currentSemester.isPresent() && currentSemester.get().getId().equals(semester.getId());
    }
}
