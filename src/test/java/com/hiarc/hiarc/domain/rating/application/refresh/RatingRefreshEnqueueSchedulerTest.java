package com.hiarc.hiarc.domain.rating.application.refresh;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * {@link RatingRefreshEnqueueScheduler} 통합 테스트.
 *
 * <p>큐는 컨텍스트가 공유하는 빈이라 앞뒤로 비운다. 다른 테스트의 승인도 승인 핸들러를 거쳐 큐에 들어올 수 있기 때문이다.
 */
class RatingRefreshEnqueueSchedulerTest extends IntegrationTestSupport {

    @Autowired
    private RatingRefreshEnqueueScheduler scheduler;

    @Autowired
    private RatingRefreshQueue queue;

    @Autowired
    private RatingRefreshCycleStats stats;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Autowired
    private MemberV3Repository memberV3Repository;

    @BeforeEach
    @AfterEach
    void drainQueue() {
        while (queue.poll() != null) {
            // 다음 테스트가 빈 큐에서 시작하게 한다.
        }
    }

    private List<Long> drained() {
        List<Long> ids = new ArrayList<>();
        Long id;
        while ((id = queue.poll()) != null) {
            ids.add(id);
        }
        return ids;
    }

    private MemberV3 approvedIn(Semester semester, String name) {
        MemberV3 member = memberV3Repository.save(MemberFixture.regularNamed(name));
        semesterMemberV3Repository.save(SemesterMemberV3.createApprovedSemesterMember(semester, member));
        return member;
    }

    @Test
    @DisplayName("현재 학기 승인 학회원만 넣고, 핸들을 다시 확인해야 하는 회원은 빼고 센다")
    void enqueuesApprovedMembersOfCurrentSemester() {
        Semester current = semesterRepository.save(SemesterFixture.inProgress(null, 2026, SemesterType.SECOND));
        Semester closed = semesterRepository.save(SemesterFixture.closed());
        MemberV3 active = approvedIn(current, "active");
        MemberV3 stale = approvedIn(current, "stale");
        stale.markHandleStale(OffsetDateTime.now());
        MemberV3 pending = memberV3Repository.save(MemberFixture.regularNamed("pending"));
        semesterMemberV3Repository.save(SemesterMemberV3.createPendingSemesterMember(current, pending));
        approvedIn(closed, "former");

        scheduler.enqueueCycle();

        assertThat(drained()).containsExactly(active.getId());
        assertThat(stats.summarize(0)).contains("enqueued=1 skippedStale=1");
    }

    @Test
    @DisplayName("이미 기다리는 회원은 다시 넣지 않는다")
    void doesNotDuplicateWaitingMember() {
        Semester current = semesterRepository.save(SemesterFixture.inProgress(null, 2026, SemesterType.SECOND));
        MemberV3 active = approvedIn(current, "active");

        scheduler.enqueueCycle();
        scheduler.enqueueCycle();

        assertThat(drained()).containsExactly(active.getId());
        assertThat(stats.summarize(0)).as("두 번째 주기에는 새로 넣은 회원이 없다").contains("enqueued=0");
    }

    @Test
    @DisplayName("진행 중인 학기가 없으면 아무도 넣지 않는다")
    void noCurrentSemester() {
        approvedIn(semesterRepository.save(SemesterFixture.closed()), "former");

        scheduler.enqueueCycle();

        assertThat(queue.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("적재 주기는 설정값을 읽는다")
    void cronFromProperty() throws NoSuchMethodException {
        Scheduled scheduled =
                RatingRefreshEnqueueScheduler.class.getMethod("enqueueCycle").getAnnotation(Scheduled.class);

        assertThat(scheduled.cron()).isEqualTo("${hiarc.rating.queue.enqueue-cron}");
    }
}
