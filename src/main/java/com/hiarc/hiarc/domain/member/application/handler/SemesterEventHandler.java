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
 * semester 컨텍스트 이벤트를 수신해 회원 등급을 파생하는 핸들러.
 *
 * <p>멱등성: 이벤트 페이로드의 스냅샷이 아니라 현재 DB 상태로부터 재계산(전량 또는 단건 순수 파생)하므로 레지스트리 재시도·재제출로 중복 실행돼도 같은 결과로
 * 수렴한다. 대상이 없으면 예외 없이 조용히 반환한다.
 *
 * <p>등급 파생 규칙은 {@link MemberRolePolicy} 하나에만 존재한다 — 관리자 임명/해제, 가입 승인, 학기 롤오버, 스터디장 자동 승급 4개 경로가 모두 이
 * 핸들러를 거쳐 같은 결과로 수렴한다.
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

    /**
     * 가입 신청 상태 변경 → 회원 등급 파생. 현재 DB 상태로부터 순수 파생({@code role = f(adminRole, status)})하므로 재실행·순서 역전에도 같은
     * 결과로 수렴한다. 대상이 없으면 조용히 반환한다.
     */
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

    /**
     * 운영진 직책 변경 → 회원 등급·직책 파생. 현재 DB 상태로부터 순수 파생({@code role = f(adminRole, status)})하므로 재실행·순서 역전에도 같은
     * 결과로 수렴한다. 대상이 없으면 조용히 반환한다.
     *
     * <p>발행은 현재 학기 SemesterMember에 대해서만 일어난다 — 회원 등급은 현재 학기 기록에서만 파생되기 때문(발행 측 가드).
     */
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

    /** REGULAR/ADMIN 전원을 ASSOCIATE로 강등한다 (공식 계정 제외). */
    private void demoteAllActiveMembers() {
        List<MemberV3> activeMembers =
                memberV3Repository.findByMemberRoleIn(List.of(MemberRole.REGULAR, MemberRole.ADMIN));
        for (MemberV3 member : activeMembers) {
            // 핸들은 바뀔 수 있으므로 공식 계정은 solved.ac 계정 번호로 판정한다.
            if (member.isOfficialAccount(officialAccountProperties.solvedAcUserId())) {
                continue;
            }
            member.updateMemberRole(MemberRole.ASSOCIATE);
            member.updateAdminRole(AdminRole.NONE);
        }
    }

    /** 신학기 SemesterMemberV3 상태로부터 등급을 파생해 재승격한다. */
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
