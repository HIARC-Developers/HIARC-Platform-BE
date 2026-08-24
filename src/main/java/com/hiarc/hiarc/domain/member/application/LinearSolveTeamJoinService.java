package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.OauthProvider;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamResponse;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveRetryPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 승인된 학회원을 LinearSolve HI-ARC 팀에 가입시킨다. 명세서 §3.6.
 *
 * <p><b>멱등하다.</b> {@code POST /team/members/} 는 이미 팀원이면 역할·권한을 건드리지 않고 {@code 200 {created:false}} 로
 * 무변경 성공을 준다. 이벤트가 몇 번 재제출돼도 결과가 같다는 뜻이며, 리스너가 그 성질에 기댄다.
 *
 * <p><b>아무것도 쓰지 않는다</b>({@code readOnly}). 실패의 흔적은 ERROR 로그와 {@code event_publication} 행뿐이다 — 무상태를
 * 택한 대가이며, 실패한 초대의 복구는 LinearSolve 화면에서 수동으로 한다.
 *
 * <p><b>재시도 판정은 리스너가 아니라 여기서 한다.</b> {@code @Transactional} 인 이 메서드가 예외를 던지면 참여 중인 트랜잭션이
 * rollback-only 로 표시돼, 리스너가 잡아 삼켜도 커밋 시점에 {@code UnexpectedRollbackException} 이 터진다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LinearSolveTeamJoinService {

    private final SemesterMemberRepository semesterMemberRepository;
    private final LinearSolvePartnerService linearSolvePartnerService;

    /**
     * 학회원 1명을 팀에 가입시킨다. 대상이 조건을 만족하지 않으면 <b>예외 없이 조용히 반환</b>한다 — 재실행이 무의미한 경우에 예외를 던지면
     * {@code EventRetryManager} 가 같은 실패를 영원히 반복한다({@code .claude/EVENT.md} 멱등 규칙 2).
     */
    @Transactional(readOnly = true)
    public void join(Long semesterMemberId) {
        SemesterMember semesterMember =
                semesterMemberRepository.findById(semesterMemberId).orElse(null);
        if (semesterMember == null) {
            log.warn("[LinearSolveTeamJoin] 학회원 {}를 찾을 수 없어 팀 가입을 건너뜁니다.", semesterMemberId);
            return;
        }

        // 이벤트 발행 이후 승인이 되돌려졌을 수 있다. 페이로드가 아니라 현재 DB 상태를 본다(멱등 규칙 1).
        if (semesterMember.getApplicationStatus() != ApplicationStatus.APPROVED) {
            log.debug(
                    "[LinearSolveTeamJoin] 승인 상태가 아니라 팀 가입을 건너뜁니다. semesterMemberId={} status={}",
                    semesterMemberId,
                    semesterMember.getApplicationStatus());
            return;
        }

        Member member = semesterMember.getMember();
        if (member == null) {
            log.warn("[LinearSolveTeamJoin] 회원이 없는 학회원이라 팀 가입을 건너뜁니다. semesterMemberId={}", semesterMemberId);
            return;
        }

        // 레거시 GOOGLE 회원의 oauthId 는 Google sub 다. 그대로 보내면 엉뚱한 사람이 팀에 편입된다(명세서 §3.6 경고).
        // 조용히 명단에서 빠지는 사람이 생기므로 반드시 흔적을 남긴다.
        if (member.getOauthProvider() != OauthProvider.LINEARSOLVE) {
            log.warn(
                    "[LinearSolveTeamJoin] LinearSolve 계정이 아니라 팀 가입에서 제외합니다 — 스터디 명단에서도 조용히 빠집니다. "
                            + "semesterMemberId={} memberId={} provider={}",
                    semesterMemberId,
                    member.getId(),
                    member.getOauthProvider());
            return;
        }

        String sub = member.getOauthId();
        if (!StringUtils.hasText(sub)) {
            log.warn(
                    "[LinearSolveTeamJoin] sub 가 비어 팀 가입을 건너뜁니다. semesterMemberId={} memberId={}",
                    semesterMemberId,
                    member.getId());
            return;
        }

        try {
            JoinTeamResponse response = linearSolvePartnerService.joinTeam(sub);
            log.info(
                    "[LinearSolveTeamJoin] 팀 가입 완료. semesterMemberId={} memberId={} created={}",
                    semesterMemberId,
                    member.getId(),
                    response.created());
        } catch (RuntimeException e) {
            // 409(already_in_another_team · seat_limit_exceeded 등) · 404 · 422 는 다시 보내도 같은 답이 온다.
            // 던지면 EventRetryManager 가 같은 실패를 반복하며 레지스트리만 부푼다 — error 로그가 유일한 흔적이다.
            if (LinearSolveRetryPolicy.isRetryable(e)) {
                throw e;
            }
            log.error(
                    "[LinearSolveTeamJoin] 재시도해도 해소되지 않는 오류라 재시도 대상에서 제외합니다. semesterMemberId={} memberId={}",
                    semesterMemberId,
                    member.getId(),
                    e);
        }
    }
}
