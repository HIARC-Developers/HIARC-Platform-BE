package com.hiarc.hiarc.domain.study.application.handler;

import com.hiarc.hiarc.domain.study.application.StudyProvisionService;
import com.hiarc.hiarc.domain.study.domain.event.StudyProvisionRequestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * 스터디 구성 변경을 LinearSolve 에 반영하는 <b>외부 연동 리스너</b>.
 *
 * <p>이름이 {@code *EventHandler} 가 아니라 {@code *EventListener} 인 것은 컨벤션이다 — 크로스 도메인 내부 전파는
 * {@code *EventHandler}, 외부 시스템 연동은 {@code *EventListener}({@code .claude/EVENT.md}).
 *
 * <p><b>멱등성 근거</b>: {@code POST /studies} 는 {@code external_id} 기준 멱등이고 {@code PUT .../members} 는
 * full-sync 라, 같은 이벤트가 몇 번 재제출돼도 결과가 같다. 이벤트가 상태 스냅샷이 아니라 ID 만 담는 것도 같은 이유다 —
 * 리스너는 항상 현재 DB 를 다시 읽는다.
 *
 * <p><b>예외를 삼키지 않는다.</b> 던져야 {@code event_publication} 에 미완료로 남아 {@code EventRetryManager} 가
 * 재시도한다. *
 * <p><b>재시도 판정은 이 리스너가 아니라 서비스가 한다</b>({@code LinearSolveRetryPolicy}). 여기서 잡아 삼키면
 * 서비스의 {@code @Transactional} 이 이미 트랜잭션을 rollback-only 로 표시한 뒤라, 정상 반환해도 커밋 시점에
 * {@code UnexpectedRollbackException} 이 터져 결국 재시도를 막지 못한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StudyProvisionEventListener {

    private final StudyProvisionService studyProvisionService;

    @ApplicationModuleListener
    public void handleStudyProvisionRequested(StudyProvisionRequestedEvent event) {
        log.debug("[StudyProvisionEventListener] 스터디 {} 프로비저닝을 시작합니다.", event.studyId());
        studyProvisionService.provision(event.studyId());
    }
}
