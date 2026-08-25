package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * {@link SemesterMemberApprovedEvent} 발행 판정을 한곳에 모은다.
 *
 * <p><b>이 이벤트에는 현재 학기 가드를 두지 않는다.</b> {@code .claude/EVENT.md} 의 「현재 학기 가드」는 <i>회원 등급이 현재 학기의
 * {@code SemesterMember} 기록에서만 파생되어야 한다</i>는 규칙에서 나온 것이라, 과거·미래 학기 승인은 의도적으로
 * {@code updateApplicationStatusOnly}(미발행) 를 탄다. 그러나 이 이벤트의 소비자는 등급이 아니라 <b>LinearSolve 팀 소속</b>이고,
 * 팀 소속은 학기와 무관하다. 요구도 "임의의 학기에 승인되면 팀에 가입시킨다"이다. 가드를 얹으면 과거·미래 학기 승인이 통째로 누락되고, 반대로
 * 기존 이벤트의 가드를 풀면 과거 학기 기록으로 {@code Member.memberRole} 이 오염된다 — 그래서 이벤트를 분리했다.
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
    public void publishIfApproved(SemesterMember semesterMember) {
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
