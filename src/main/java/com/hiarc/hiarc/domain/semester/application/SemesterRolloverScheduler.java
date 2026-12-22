package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterClosedEvent;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterStartedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 등급 재산정 등 파생 작업은 직접 처리하지 않고 {@link SemesterClosedEvent}/{@link SemesterStartedEvent} 로 전파.
 * 예외는 삼키지 않으며, 실패 시 전체 롤백 후 다음 주기·수동 재실행으로 복구
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SemesterRolloverScheduler {

    private final SemesterRepository semesterRepository;
    private final SemesterQueryService semesterQueryService;
    private final ApplicationEventPublisher eventPublisher;

    @Scheduled(cron = "0 0 0 1 3,9 *")
    @Transactional
    public void rolloverSemester() {
        Semester current = semesterQueryService.getCurrentSemester().orElse(null);
        if (current == null) {
            log.info("[학기 전환] 현재 진행 중인 학기가 없어 롤오버를 건너뜁니다.");
            return;
        }

        current.close();
        log.info("[학기 전환] {}년 {}학기를 CLOSED로 변경했습니다.", current.getSemesterYear(), current.getSemesterType());
        eventPublisher.publishEvent(new SemesterClosedEvent(current.getId()));

        Semester next = semesterQueryService.findNextSemester(current).orElse(null);
        if (next == null) {
            next = semesterRepository.save(Semester.createNextSemester(current));
            next.prepare();
        }

        if (next.getSemesterStatus() == ActiveStatus.PREPARING) {
            next.start();
            log.info("[학기 전환] {}년 {}학기를 IN_PROGRESS로 변경했습니다.", next.getSemesterYear(), next.getSemesterType());
            eventPublisher.publishEvent(new SemesterStartedEvent(next.getId()));
        } else {
            log.warn(
                    "[학기 전환] 다음 학기 {}년 {}학기가 PREPARING 상태가 아닙니다. 현재 상태: {} — 시작을 건너뜁니다.",
                    next.getSemesterYear(),
                    next.getSemesterType(),
                    next.getSemesterStatus());
        }
    }
}
