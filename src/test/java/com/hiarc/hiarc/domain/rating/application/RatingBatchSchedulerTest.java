package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;

/** {@link RatingBatchScheduler} 통합 테스트. */
class RatingBatchSchedulerTest extends IntegrationTestSupport {

    @Autowired
    private RatingBatchScheduler scheduler;

    @Autowired
    private RatingV3Repository ratingV3Repository;

    @PersistenceContext
    private EntityManager em;

    @Test
    @DisplayName("resetDailyStatus 는 rating_v3 의 일일 점수를 0 으로 되돌리고 스트릭을 하루 넘긴다")
    void resetDailyStatusClearsDailyScore() {
        MemberV3 member = MemberFixture.regularNamed("daily");
        em.persist(member);
        RatingV3 rating = RatingV3.createFor(member);
        rating.increaseScore(50);
        ratingV3Repository.save(rating);
        em.flush();

        scheduler.resetDailyStatus();
        em.clear();

        RatingV3 reloaded = ratingV3Repository.findByMember(member).orElseThrow();
        assertThat(reloaded.getDailyScore()).isZero();
        assertThat(reloaded.getTotalScore()).as("총점은 건드리지 않는다").isEqualTo(50);
        assertThat(reloaded.getStreak().getStreakData())
                .as("어제(방금 넘긴 날) 푼 기록이 두 번째 칸으로 밀린다")
                .startsWith("01");
        assertThat(reloaded.getStreak().getDataBasedAt()).isEqualTo(Rating.currentServiceDate());
    }

    @Test
    @DisplayName("06:00 크론으로 돈다")
    void scheduledAtSixAm() throws NoSuchMethodException {
        Scheduled scheduled =
                RatingBatchScheduler.class.getDeclaredMethod("resetDailyStatus").getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron()).isEqualTo("0 0 6 * * *");
    }
}
