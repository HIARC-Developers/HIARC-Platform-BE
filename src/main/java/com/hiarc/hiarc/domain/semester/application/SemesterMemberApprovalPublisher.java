package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * {@link SemesterMemberApprovedEvent} 발행 판정을 한곳에 모은다.
 *
 * <p><b>이 이벤트에는 현재 학기 가드를 두지 않는다.</b> {@code .claude/EVENT.md} 의 「현재 학기 가드」는 <i>회원 등급이 현재 학기의
 * {@code SemesterMemberV3} 기록에서만 파생되어야 한다</i>는 규칙에서 나온 것이라, 과거·미래 학기 승인은 의도적으로
 * {@code updateApplicationStatusOnly}(미발행) 를 탄다. 이 이벤트는 등급이 아니라 "어느 학기에서든 승인됐다"는 사실을 알린다.
 * 기존 이벤트의 가드를 풀면 과거 학기 기록으로 {@code MemberV3.memberRole} 이 오염되므로 이벤트를 분리했다.
 *
 * <p><b>지금은 받는 쪽이 없다.</b> 처음 소비자였던 LinearSolve 팀 자동 가입은 #192 에서 지웠고, 레이팅 우선 갱신(#197)이 이 이벤트를
 * 다시 받는다. 받는 쪽이 없어도 발행은 그대로 둔다. 가드 없이 발행하는 결정도 바꾸지 않고, 어느 학기 승인에 반응할지는 받는 쪽 핸들러가
 * 현재 DB 상태를 다시 읽어 정한다. Modulith 는 리스너가 없는 이벤트를 {@code event_publication} 에 저장하지 않으므로 받는 쪽이 없는
 * 동안의 승인은 기록으로 남지 않는다.
 *
 * <p>발행 지점이 4개 서비스에 흩어져 있어, 이 판단이 흩어지면 누군가 "버그"로 보고 되돌린다. 판정을 여기 한 곳에만 둔다.
 *
 * <p>발행 전략은 <b>서비스 레벨 {@code publishEvent}</b>(EVENT.md 전략 2)다. 엔티티 {@code registerEvent} 를 쓰지 않는 이유는
 * {@code updateApplicationStatusOnly} 경로에 명시적 {@code save()} 가 없어 발행 자체가 일어나지 않기 때문이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SemesterMemberApprovalPublisher {

    private final ApplicationEventPublisher eventPublisher;

    /**
     * 승인된 학회원이면 {@link SemesterMemberApprovedEvent} 를 발행한다. 학기는 보지 않는다(위 클래스 주석).
     *
     * <p>신규 엔티티는 반드시 {@code save()} <b>뒤에</b> 넘겨야 한다 — id 가 null 이면 리스너가 대상을 찾을 수 없다. 그 경우 예외를
     * 던지는 대신 경고만 남기고 반환한다: 발행 실패가 승인 트랜잭션 자체를 깨서는 안 된다.
     */
    public void publishIfApproved(SemesterMemberV3 semesterMember) {
        if (semesterMember == null || semesterMember.getApplicationStatus() != ApplicationStatus.APPROVED) {
            return;
        }
        if (semesterMember.getId() == null || semesterMember.getMember() == null) {
            log.warn("[SemesterMemberApproval] 아직 저장되지 않았거나 회원이 없는 학회원이라 승인 이벤트를 발행하지 않는다.");
            return;
        }
        eventPublisher.publishEvent(new SemesterMemberApprovedEvent(
                semesterMember.getId(), semesterMember.getMember().getId()));
    }
}
