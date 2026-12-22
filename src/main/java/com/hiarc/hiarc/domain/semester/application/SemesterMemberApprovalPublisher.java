package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 등급이 아닌 승인 사실을 알리는 이벤트라 현재 학기 가드를 의도적으로 두지 않음. 반응할 학기는 받는 쪽(레이팅 우선 갱신)이 결정.
 * 등급용 이벤트의 가드를 풀면 과거 학기 기록으로 {@code MemberV3.memberRole} 이 오염되므로 별도 이벤트로 분리
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SemesterMemberApprovalPublisher {

    private final ApplicationEventPublisher eventPublisher;

    /**
     * id 가 null 이면 리스너가 대상을 찾을 수 없으므로, 신규 엔티티는 반드시 {@code save()} 뒤에 전달.
     * 발행 실패로 승인 트랜잭션이 깨지지 않도록 예외 대신 경고만 기록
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
