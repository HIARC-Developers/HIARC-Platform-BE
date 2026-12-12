package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;

/** {@link RatingBatchScheduler} 통합 테스트. */
class RatingBatchSchedulerTest extends IntegrationTestSupport {

    @Autowired
    private RatingBatchScheduler scheduler;

    @Autowired
    private RatingV2Repository ratingV2Repository;

    @PersistenceContext
    private EntityManager em;

    @Test
    @DisplayName("resetDailyStatus 는 rating_v2 의 일일 점수를 벌크로 초기화한다")
    void resetDailyStatusClearsDailyScore() {
        LegacyMember member = LegacyFixture.member("daily");
        em.persist(member);
        RatingV2 rating = RatingV2.createFor(member);
        rating.increaseScore(50);
        ratingV2Repository.save(rating);
        em.flush();

        scheduler.resetDailyStatus();
        em.clear();

        RatingV2 reloaded = ratingV2Repository.findByMember(member).orElseThrow();
        assertThat(reloaded.getDailyScore()).isZero();
        assertThat(reloaded.getTotalScore()).as("총점은 건드리지 않는다").isEqualTo(50);
    }

    @Test
    @DisplayName("구 테이블에 쓰지 않으므로 스케줄로 돌지 않는다")
    void noScheduledEntryPoints() {
        assertThat(Arrays.stream(RatingBatchScheduler.class.getDeclaredMethods()))
                .noneMatch(method -> method.isAnnotationPresent(Scheduled.class));
    }
}
