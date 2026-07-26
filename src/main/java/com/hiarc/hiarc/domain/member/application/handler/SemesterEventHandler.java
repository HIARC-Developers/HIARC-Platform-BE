package com.hiarc.hiarc.domain.member.application.handler;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.service.MemberRolePolicy;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberStatusChangedEvent;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterStartedEvent;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * semester 컨텍스트 이벤트를 수신해 회원 등급을 파생하는 핸들러.
 *
 * <p>멱등성: 현재 상태로부터 전체 회원 등급을 전량 재계산하므로 레지스트리 재시도·재제출로 중복 실행돼도 같은 결과로 수렴한다. 대상 학기가 없으면 예외 없이 조용히
 * 반환한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SemesterEventHandler {

    private static final String OFFICIAL_ACCOUNT_EMAIL = "hiarc.official@gmail.com";

    private final MemberRepository memberRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final MemberRolePolicy memberRolePolicy;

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
        SemesterMember semesterMember =
                semesterMemberRepository.findById(event.semesterMemberId()).orElse(null);
        if (semesterMember == null) {
            log.warn("[SemesterEventHandler] SemesterMember {}를 찾을 수 없어 등급 파생을 건너뜁니다.", event.semesterMemberId());
            return;
        }

        Member member = semesterMember.getMember();
        MemberRole derived =
                memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus());
        member.updateMemberRole(derived);
        log.info(
                "[SemesterEventHandler] 회원 {} 등급을 {}로 파생했습니다. (신청 상태: {})",
                member.getId(),
                derived,
                semesterMember.getApplicationStatus());
    }

    /** REGULAR/ADMIN 전원을 ASSOCIATE로 강등한다 (공식 계정 제외). */
    private void demoteAllActiveMembers() {
        List<Member> activeMembers =
                memberRepository.findByMemberRoleOrMemberRole(MemberRole.REGULAR, MemberRole.ADMIN);
        for (Member member : activeMembers) {
            if (OFFICIAL_ACCOUNT_EMAIL.equals(member.getEmail())) {
                continue;
            }
            member.updateMemberRole(MemberRole.ASSOCIATE);
            member.updateAdminRole(AdminRole.NONE);
        }
    }

    /** 신학기 SemesterMember 상태로부터 등급을 파생해 재승격한다. */
    private void repromoteBySemesterMembers(Semester semester) {
        for (SemesterMember semesterMember : semesterMemberRepository.findBySemesterAndAdminRoleNotNone(semester)) {
            Member member = semesterMember.getMember();
            member.updateMemberRole(
                    memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus()));
            member.updateAdminRole(semesterMember.getAdminRole());
        }
        for (SemesterMember semesterMember : semesterMemberRepository.findBySemesterAndAdminRoleNone(semester)) {
            Member member = semesterMember.getMember();
            member.updateMemberRole(
                    memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus()));
        }
    }
}
