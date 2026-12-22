package com.hiarc.hiarc.domain.member.application.handler;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.service.MemberRolePolicy;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberAdminRoleChangedEvent;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberStatusChangedEvent;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterStartedEvent;
import com.hiarc.hiarc.global.properties.OfficialAccountProperties;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * 이벤트 페이로드가 아닌 현재 DB 상태로 등급을 재계산하므로, 중복 실행·순서 역전에도 같은 결과로 수렴(멱등).
 * 파생 규칙은 {@link MemberRolePolicy} 에만 존재하며 운영진 임명·해제, 가입 승인, 학기 롤오버, 스터디장 승급이 모두 이 핸들러를 경유
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SemesterEventHandler {

    private final MemberV3Repository memberV3Repository;
    private final SemesterRepository semesterRepository;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final MemberRolePolicy memberRolePolicy;
    private final OfficialAccountProperties officialAccountProperties;

    @ApplicationModuleListener
    public void handleSemesterStarted(SemesterStartedEvent event) {
        Semester semester = semesterRepository.findById(event.semesterId()).orElse(null);
        if (semester == null) {
            log.warn("[SemesterEventHandler] 학기 {}를 찾을 수 없어 등급 재계산을 건너뜁니다.", event.semesterId());
            return;
        }

        log.info(
                "[SemesterEventHandler] {}년 {}학기 시작에 따른 회원 등급 전량 재계산을 시작합니다.",
                semester.getSemesterYear(),
                semester.getSemesterType());

        demoteAllActiveMembers();
        repromoteBySemesterMembers(semester);

        log.info("[SemesterEventHandler] 회원 등급 재계산이 완료되었습니다.");
    }

    @ApplicationModuleListener
    public void handleSemesterMemberStatusChanged(SemesterMemberStatusChangedEvent event) {
        SemesterMemberV3 semesterMember =
                semesterMemberV3Repository.findById(event.semesterMemberV3Id()).orElse(null);
        if (semesterMember == null) {
            log.warn("[SemesterEventHandler] SemesterMemberV3 {}를 찾을 수 없어 등급 파생을 건너뜁니다.", event.semesterMemberV3Id());
            return;
        }

        MemberV3 member = semesterMember.getMember();
        MemberRole derived =
                memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus());
        member.updateMemberRole(derived);
        log.info(
                "[SemesterEventHandler] 회원 {} 등급을 {}로 파생했습니다. (신청 상태: {})",
                member.getId(),
                derived,
                semesterMember.getApplicationStatus());
    }

    /** 회원 등급은 현재 학기 기록에서만 파생되므로, 발행 측 가드로 현재 학기 SemesterMember 에 대해서만 발행되는 이벤트 */
    @ApplicationModuleListener
    public void handleSemesterMemberAdminRoleChanged(SemesterMemberAdminRoleChangedEvent event) {
        SemesterMemberV3 semesterMember =
                semesterMemberV3Repository.findById(event.semesterMemberV3Id()).orElse(null);
        if (semesterMember == null) {
            log.warn("[SemesterEventHandler] SemesterMemberV3 {}를 찾을 수 없어 직책 파생을 건너뜁니다.", event.semesterMemberV3Id());
            return;
        }

        MemberV3 member = semesterMember.getMember();
        MemberRole derived =
                memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus());
        member.updateMemberRole(derived);
        member.updateAdminRole(semesterMember.getAdminRole());
        log.info(
                "[SemesterEventHandler] 회원 {} 등급을 {}로, 직책을 {}로 파생했습니다.",
                member.getId(),
                derived,
                semesterMember.getAdminRole());
    }

    private void demoteAllActiveMembers() {
        List<MemberV3> activeMembers =
                memberV3Repository.findByMemberRoleIn(List.of(MemberRole.REGULAR, MemberRole.ADMIN));
        for (MemberV3 member : activeMembers) {
            // 핸들은 바뀔 수 있으므로 공식 계정은 solved.ac 계정 번호로 판정
            if (member.isOfficialAccount(officialAccountProperties.solvedAcUserId())) {
                continue;
            }
            member.updateMemberRole(MemberRole.ASSOCIATE);
            member.updateAdminRole(AdminRole.NONE);
        }
    }

    private void repromoteBySemesterMembers(Semester semester) {
        for (SemesterMemberV3 semesterMember : semesterMemberV3Repository.findBySemesterAndAdminRoleNotNone(semester)) {
            MemberV3 member = semesterMember.getMember();
            member.updateMemberRole(
                    memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus()));
            member.updateAdminRole(semesterMember.getAdminRole());
        }
        for (SemesterMemberV3 semesterMember : semesterMemberV3Repository.findBySemesterAndAdminRoleNone(semester)) {
            MemberV3 member = semesterMember.getMember();
            member.updateMemberRole(
                    memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus()));
        }
    }
}
