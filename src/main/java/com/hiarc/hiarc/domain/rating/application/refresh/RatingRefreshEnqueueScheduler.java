package com.hiarc.hiarc.domain.rating.application.refresh;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 큐에 남은 인원이 있으면 직전 주기가 제시간에 끝나지 않은 것이라 지표를 WARN 으로 기록(이미 기다리는 회원은 중복 추가 없음).
 * 핸들을 다시 확인해야 하는 회원은 제외하며, 판정은 {@link MemberV3#needsHandleRecheck()} 로 일원화
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingRefreshEnqueueScheduler {

    private final SemesterRepository semesterRepository;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final RatingRefreshQueue queue;
    private final RatingRefreshCycleStats stats;

    @Scheduled(cron = "${hiarc.rating.queue.enqueue-cron}")
    @Transactional(readOnly = true)
    public void enqueueCycle() {
        logPreviousCycle();

        Semester semester = semesterRepository
                .findBySemesterStatus(ActiveStatus.IN_PROGRESS)
                .orElse(null);
        if (semester == null) {
            stats.startCycle(Instant.now(), 0, 0);
            log.info("rating-enqueue 진행 중인 학기가 없어 넣을 회원이 없다");
            return;
        }

        List<SemesterMemberV3> approved = semesterMemberV3Repository.findWithMemberBySemesterAndApplicationStatus(
                semester, ApplicationStatus.APPROVED);
        int enqueued = 0;
        int skippedStale = 0;
        for (SemesterMemberV3 semesterMember : approved) {
            MemberV3 member = semesterMember.getMember();
            if (member.needsHandleRecheck()) {
                skippedStale++;
                continue;
            }
            if (queue.enqueue(member.getId())) {
                enqueued++;
            }
        }
        stats.startCycle(Instant.now(), enqueued, skippedStale);
    }

    private void logPreviousCycle() {
        if (!stats.hasCycle()) {
            return;
        }
        int leftover = queue.size();
        String summary = stats.summarize(leftover);
        if (leftover > 0) {
            log.warn(summary);
        } else {
            log.info(summary);
        }
    }
}
