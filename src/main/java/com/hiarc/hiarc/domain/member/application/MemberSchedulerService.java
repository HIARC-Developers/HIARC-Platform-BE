package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학기 전환 시 회원 등급 재산정 (과도기).
 *
 * <p>M3-A1에서 자체 cron이 {@code SemesterRolloverScheduler}로 이관되어 이 클래스는 스케줄러가 동기 호출하는 등급 재산정만 남았다. M3-A2에서
 * 이벤트 핸들러로 이관 후 M3-A3에서 삭제 예정.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberSchedulerService {

    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterQueryService semesterQueryService;

    @Transactional
    public void updateRegularMembersToAssociate() {
        log.info("[학기 시작] 새로운 학기 시작에 따른 회원 권한 업데이트를 시작합니다.");

        try {
            // 1. 학기 상태 변경
            updateSemesterStatus();

            // 2. 회원 권한 업데이트
            updateMemberRoles();

            log.info("[학기 시작] 회원 권한 업데이트가 완료되었습니다.");

        } catch (Exception e) {
            log.error("학기 시작 시 회원 권한 업데이트 중 오류가 발생했습니다.", e);
        }
    }

    private void updateSemesterStatus() {
        Semester currentSemester = semesterQueryService.getCurrentSemester().orElse(null);

        if (currentSemester == null) {
            log.info("현재 진행 중인 학기가 없습니다.");
            return;
        }

        log.info("현재 진행 중인 학기: {}년 {}학기", currentSemester.getSemesterYear(), currentSemester.getSemesterType());

        // 현재 학기를 CLOSED로 변경
        currentSemester.close();
        log.info(
                "현재 학기 {}년 {}학기를 CLOSED 상태로 변경했습니다.",
                currentSemester.getSemesterYear(),
                currentSemester.getSemesterType());

        // 다음 학기 조회
        Semester nextSemester =
                semesterQueryService.findNextSemester(currentSemester).orElse(null);
        if (nextSemester == null) {
            nextSemester = semesterRepository.save(Semester.createNextSemester(currentSemester));
            nextSemester.prepare();
        }

        // 다음 학기가 PREPARING 상태인지 확인
        if (nextSemester.getSemesterStatus() == ActiveStatus.PREPARING) {
            nextSemester.start();
            log.info(
                    "다음 학기 {}년 {}학기를 IN_PROGRESS 상태로 변경했습니다.",
                    nextSemester.getSemesterYear(),
                    nextSemester.getSemesterType());
        } else {
            log.warn(
                    "다음 학기 {}년 {}학기가 PREPARING 상태가 아닙니다. 현재 상태: {}",
                    nextSemester.getSemesterYear(),
                    nextSemester.getSemesterType(),
                    nextSemester.getSemesterStatus());
        }
    }

    // 회원 권한을 업데이트합니다. (과도기: SemesterRolloverScheduler가 동기 호출 — M3-A3에서 제거)
    @Transactional
    public void updateMemberRoles() {
        // 현재 활성화된 학기 조회 (방금 전에 IN_PROGRESS로 변경된 학기)
        Semester activeSemester = semesterQueryService.getCurrentSemester().orElse(null);

        if (activeSemester == null) {
            log.info("활성화된 학기가 없습니다.");
            return;
        }

        log.info("활성화된 학기: {}년 {}학기", activeSemester.getSemesterYear(), activeSemester.getSemesterType());

        // 1. 모든 Regular, Admin 회원들을 Associate로 변경
        updateAllRegularMembersToAssociate();

        // 2. ADMIN 권한을 가진 SemesterMember 조회 (AdminRole != NONE)
        List<SemesterMember> adminSemesterMembers =
                semesterMemberRepository.findBySemesterAndAdminRoleNotNone(activeSemester);

        log.info("현재 학기에서 ADMIN 권한을 가진 SemesterMember 수: {}명", adminSemesterMembers.size());

        // 3. ADMIN 권한을 가진 SemesterMember에 연결된 Member들의 MemberRole을 ADMIN으로 변경하고, AdminRole을 SemesterMember의 AdminRole로
        // 변경
        updateAdminMemberRoles(adminSemesterMembers);

        // 4. AdminRole == NONE인 SemesterMember에 연결된 Member들을 ApplicationStatus에 따라 변경
        updateNonAdminMemberRoles(activeSemester);
    }

    // 모든 Regular 회원들을 Associate로 변경합니다.
    private void updateAllRegularMembersToAssociate() {
        List<Member> regularMembers =
                memberRepository.findByMemberRoleOrMemberRole(MemberRole.REGULAR, MemberRole.ADMIN);

        if (regularMembers.isEmpty()) {
            log.info("Regular 및 Admin 권한을 가진 회원이 없습니다.");
            return;
        }

        int updatedCount = 0;
        for (Member member : regularMembers) {
            if (member.getEmail().equals("hiarc.official@gmail.com")) {
                continue;
            }
            member.updateMemberRole(MemberRole.ASSOCIATE);
            member.updateAdminRole(AdminRole.NONE);
            updatedCount++;
            log.info("회원 ID {}의 MemberRole을 REGULAR, ADMIN에서 ASSOCIATE로 변경했습니다.", member.getId());
        }

        log.info("총 {}명의 Regular 및 Admin 회원을 Associate로 변경했습니다.", updatedCount);
    }

    // ADMIN 권한을 가진 SemesterMember에 연결된 Member들의 MemberRole을 ADMIN으로 변경하고, AdminRole을 SemesterMember의 AdminRole로 변경합니다.
    private void updateAdminMemberRoles(List<SemesterMember> adminSemesterMembers) {
        if (adminSemesterMembers.isEmpty()) {
            log.info("ADMIN 권한을 가진 SemesterMember가 없습니다.");
            return;
        }

        for (SemesterMember semesterMember : adminSemesterMembers) {
            Member member = semesterMember.getMember();
            if (member.getMemberRole() != MemberRole.ADMIN) {
                member.updateMemberRole(MemberRole.ADMIN);
                log.info("회원 ID {}의 MemberRole을 ADMIN으로 변경했습니다.", member.getId());
            }

            if (member.getAdminRole() != semesterMember.getAdminRole()) {
                member.updateAdminRole(semesterMember.getAdminRole());
                log.info("회원 ID {}의 AdminRole을 {}로 변경했습니다.", member.getId(), semesterMember.getAdminRole());
            }
        }
    }

    // AdminRole == NONE인 SemesterMember에 연결된 Member들을 ApplicationStatus에 따라 변경합니다.
    private void updateNonAdminMemberRoles(Semester activeSemester) {
        List<SemesterMember> nonAdminSemesterMembers =
                semesterMemberRepository.findBySemesterAndAdminRoleNone(activeSemester);

        int associateCount = 0;
        int regularCount = 0;

        for (SemesterMember semesterMember : nonAdminSemesterMembers) {
            Member member = semesterMember.getMember();

            if (semesterMember.getApplicationStatus() == ApplicationStatus.APPROVED) {
                // ApplicationStatus가 APPROVED라면 REGULAR로 변경
                if (member.getMemberRole() != MemberRole.REGULAR) {
                    member.updateMemberRole(MemberRole.REGULAR);
                    regularCount++;
                    log.info("회원 ID {}의 MemberRole을 REGULAR로 변경했습니다. (ApplicationStatus: APPROVED)", member.getId());
                }
            } else {
                // 그 외의 경우 ASSOCIATE로 변경
                if (member.getMemberRole() != MemberRole.ASSOCIATE) {
                    member.updateMemberRole(MemberRole.ASSOCIATE);
                    associateCount++;
                    log.info(
                            "회원 ID {}의 MemberRole을 ASSOCIATE로 변경했습니다. (ApplicationStatus: {})",
                            member.getId(),
                            semesterMember.getApplicationStatus());
                }
            }
        }

        log.info(
                "AdminRole == NONE인 SemesterMember에 연결된 회원 중 REGULAR로 변경된 회원: {}명, ASSOCIATE로 변경된 회원: {}명",
                regularCount,
                associateCount);
    }
}
