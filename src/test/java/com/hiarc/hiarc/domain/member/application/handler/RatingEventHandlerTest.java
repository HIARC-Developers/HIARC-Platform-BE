package com.hiarc.hiarc.domain.member.application.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.event.MemberHandleExpiredEvent;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;

/**
 * {@link RatingEventHandler} 통합 테스트.
 *
 * <p>{@code @ApplicationModuleListener} 는 커밋 뒤에 실행되므로 {@link TestTransaction} 으로 커밋한다. 커밋한 행은 {@code @AfterEach} 에서
 * 지운다.
 */
class RatingEventHandlerTest extends IntegrationTestSupport {

    @Autowired
    private MemberV3Repository memberV3Repository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUpCommittedData() {
        jdbcTemplate.update("DELETE FROM event_publication");
        jdbcTemplate.update("DELETE FROM member_v3");
    }

    private void publishAndCommit(MemberHandleExpiredEvent event) {
        eventPublisher.publishEvent(event);
        TestTransaction.flagForCommit();
        TestTransaction.end();
    }

    private MemberV3 reload(MemberV3 member) {
        return memberV3Repository.findById(member.getId()).orElseThrow();
    }

    @Test
    @DisplayName("조회에 쓴 핸들이 지금 핸들과 같으면 핸들을 다시 확인해야 하는 회원으로 둔다")
    void marksStale() {
        MemberV3 member = memberV3Repository.save(MemberFixture.regularNamed("alpha"));

        publishAndCommit(new MemberHandleExpiredEvent(member.getId(), "Alpha_Handle"));

        MemberV3 reloaded = reload(member);
        assertThat(reloaded.getHandle()).isEqualTo("alpha_handle");
        assertThat(reloaded.getHandleStaleAt()).isNotNull();
        assertThat(reloaded.needsHandleRecheck()).isTrue();
    }

    @Test
    @DisplayName("그사이 다시 로그인해 핸들이 바뀌었으면 아무것도 하지 않는다")
    void ignoresWhenHandleChanged() {
        MemberV3 member = memberV3Repository.save(MemberFixture.regularNamed("alpha"));
        member.syncHandle("renamed");

        publishAndCommit(new MemberHandleExpiredEvent(member.getId(), "alpha_handle"));

        MemberV3 reloaded = reload(member);
        assertThat(reloaded.getHandle()).isEqualTo("renamed");
        assertThat(reloaded.getHandleStaleAt()).isNull();
    }

    @Test
    @DisplayName("이미 낡았다고 표시된 회원이면 처음 시각을 지킨다")
    void keepsFirstStaleTime() {
        MemberV3 member = memberV3Repository.save(MemberFixture.regularNamed("alpha"));
        OffsetDateTime first = OffsetDateTime.now().minusDays(1);
        member.markHandleStale(first);

        publishAndCommit(new MemberHandleExpiredEvent(member.getId(), "alpha_handle"));

        assertThat(reload(member).getHandleStaleAt().toInstant())
                .isCloseTo(first.toInstant(), within(1, ChronoUnit.MILLIS));
    }

    @Test
    @DisplayName("회원이 없으면 조용히 끝내고 발행을 완료한다")
    void missingMember() {
        publishAndCommit(new MemberHandleExpiredEvent(-1L, "ghost"));

        Integer incomplete = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_publication WHERE completion_date IS NULL", Integer.class);
        assertThat(incomplete).isZero();
    }
}
