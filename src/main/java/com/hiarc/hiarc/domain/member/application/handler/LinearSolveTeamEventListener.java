package com.hiarc.hiarc.domain.member.application.handler;

import com.hiarc.hiarc.domain.member.application.LinearSolveTeamJoinService;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * 학회원 승인을 LinearSolve 팀 가입으로 잇는 <b>외부 연동 리스너</b>.
 *
 * <p>이름이 {@code *EventHandler} 가 아니라 {@code *EventListener} 인 것은 컨벤션이다 — 크로스 도메인 내부 전파는
 * {@code *EventHandler}, 외부 시스템 연동은 {@code *EventListener}({@code .claude/EVENT.md}).
 *
 * <p><b>멱등성 근거</b>: {@code POST /team/members/} 는 이미 팀원이면 역할·권한을 일절 건드리지 않고 무변경 성공을 준다(명세서 §3.6).
 * 같은 이벤트가 몇 번 재제출돼도 결과가 같다. 이벤트가 상태 스냅샷이 아니라 ID 만 담는 것도 같은 이유다 — 서비스가 항상 현재 DB 를 다시 읽는다.
 *
 * <p><b>예외를 삼키지 않는다.</b> 던져야 {@code event_publication} 에 미완료로 남아 {@code EventRetryManager} 가 재제출한다.
 * 재시도해도 소용없는 오류는 {@link LinearSolveTeamJoinService} 가 이미 안에서 걸러 정상 반환한 뒤다 — 판정을 여기서 하면
 * 서비스의 {@code @Transactional} 이 rollback-only 로 표시한 뒤라 커밋 시점에 {@code UnexpectedRollbackException} 이 터진다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LinearSolveTeamEventListener {

    private final LinearSolveTeamJoinService linearSolveTeamJoinService;

    @ApplicationModuleListener
    public void handleSemesterMemberApproved(SemesterMemberApprovedEvent event) {
        log.debug("[LinearSolveTeamEventListener] 학회원 {} 의 팀 가입을 시작합니다.", event.semesterMemberId());
        linearSolveTeamJoinService.join(event.semesterMemberId());
    }
}
