package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link RatingV2Repository} 조회 메서드 통합 테스트.
 *
 * <p>여기서 고정하려는 것은 <b>매핑이 실제로 성립하는지</b>다 — {@code RatingV2} 가 {@code member_id} FK 를 소유하는 방향이 맞는지,
 * 핸들 조회가 {@code member} 를 거쳐 대소문자 무관으로 되는지.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RatingV2RepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private RatingV2Repository ratingV2Repository;

    @Test
    @DisplayName("회원으로 레이팅을 찾는다")
    void findsByMember() {
        Member member = EntityPersister.member(em, "회원", Tier.GOLD_5, 0);
        EntityPersister.ratingV2(em, member, Tier.GOLD_3, 120);
        em.clear();

        RatingV2 found = ratingV2Repository.findByMember(member).orElseThrow();

        assertThat(found.getTier()).isEqualTo(Tier.GOLD_3);
        assertThat(found.getTotalScore()).isEqualTo(120);
    }

    @Test
    @DisplayName("레이팅이 없는 회원이면 비어 있다")
    void returnsEmptyWhenAbsent() {
        Member member = EntityPersister.member(em, "레이팅없음", Tier.GOLD_5, 0);
        em.clear();

        assertThat(ratingV2Repository.findByMember(member)).isEmpty();
    }

    @Test
    @DisplayName("핸들 대소문자가 달라도 찾는다 — LinearSolve 응답의 정규화 핸들을 되매기는 경로다")
    void findsByHandleIgnoringCase() {
        Member member = EntityPersister.member(em, "handleowner", Tier.SILVER_1, 0);
        EntityPersister.ratingV2(em, member, Tier.SILVER_1, 30);
        em.clear();

        // 픽스처가 부여하는 핸들은 "handleowner_handle" 이다.
        assertThat(ratingV2Repository.findByMemberLinearSolveHandleIgnoreCase("HANDLEOWNER_HANDLE"))
                .isPresent();
        assertThat(ratingV2Repository.findByMemberLinearSolveHandleIgnoreCase("handleowner_handle"))
                .isPresent();
    }

    @Test
    @DisplayName("존재하지 않는 핸들이면 비어 있다")
    void returnsEmptyForUnknownHandle() {
        assertThat(ratingV2Repository.findByMemberLinearSolveHandleIgnoreCase("없는핸들"))
                .isEmpty();
    }

    @Test
    @DisplayName("회원 목록으로 레이팅을 한 번에 읽는다 — 배치가 쓰는 경로다")
    void findsAllByMemberIn() {
        Member a = EntityPersister.member(em, "회원A", Tier.GOLD_5, 0);
        Member b = EntityPersister.member(em, "회원B", Tier.GOLD_5, 0);
        Member c = EntityPersister.member(em, "회원C", Tier.GOLD_5, 0);
        EntityPersister.ratingV2(em, a, Tier.GOLD_5, 10);
        EntityPersister.ratingV2(em, b, Tier.GOLD_4, 20);
        EntityPersister.ratingV2(em, c, Tier.GOLD_3, 30);
        em.clear();

        List<RatingV2> found = ratingV2Repository.findAllByMemberIn(List.of(a, b));

        assertThat(found).hasSize(2).extracting(RatingV2::getTotalScore).containsExactlyInAnyOrder(10, 20);
    }

    @Nested
    @DisplayName("resetAllDailyScoreAndStreak — 스트릭 하루 넘김의 정본")
    class ResetDailyStatus {

        /**
         * 삭제된 {@code Streak.advanceOneDay()} 가 갖고 있던 규칙을 그대로 옮겨 온 케이스들이다.
         *
         * <p>두 구현은 삭제 전에 대조했고 결과가 같았다 — 현재 스트릭 유지/리셋, 시작일 처리, 오른쪽 시프트(365자 유지), 기준일 갱신 네 가지가
         * 모두 일치한다. 이제 이 쿼리가 유일한 구현이므로 <b>규칙의 보관 장소도 여기</b>다.
         */
        private final LocalDate today = LocalDate.of(2026, 5, 20);

        /**
         * 스트릭 상태를 <b>직접</b> 세운다.
         *
         * <p>{@code increaseScore} 를 먼저 부르고 스트릭을 나중에 덮어쓰는 순서가 중요하다 — {@code increaseScore} 는 일일 임계에
         * 도달하면 스스로 {@code completeDailyStreak()} 를 불러 맨 앞 글자를 {@code '1'} 로 바꾼다. 순서를 뒤집으면 "어제 풀지
         * 않았다" 로 세운 상태가 조용히 뒤집힌다.
         */
        private RatingV2 ratingWithStreak(String name, boolean solvedYesterday, int currentStreak, int dailyScore) {
            Member member = EntityPersister.member(em, name, Tier.GOLD_5, 0);
            RatingV2 rating = EntityPersister.ratingV2(em, member, Tier.GOLD_5, 0);
            rating.increaseScore(dailyScore);

            String streakData = (solvedYesterday ? "1" : "0") + "0".repeat(364);
            ReflectionTestUtils.setField(rating.getStreak(), "streakData", streakData);
            ReflectionTestUtils.setField(rating.getStreak(), "currentStreak", currentStreak);
            ReflectionTestUtils.setField(rating.getStreak(), "startedAt", LocalDate.of(2026, 1, 1));
            em.flush();
            return rating;
        }

        @Test
        @DisplayName("어제 풀었으면 현재 스트릭과 시작일을 유지한다")
        void keepsStreakWhenYesterdaySolved() {
            RatingV2 rating = ratingWithStreak("유지", true, 5, 0);
            em.clear();

            ratingV2Repository.resetAllDailyScoreAndStreak(today);

            RatingV2 reloaded = ratingV2Repository.findById(rating.getId()).orElseThrow();
            assertThat(reloaded.getStreak().getCurrentStreak()).isEqualTo(5);
            assertThat(reloaded.getStreak().getStartedAt()).isEqualTo(LocalDate.of(2026, 1, 1));
            assertThat(reloaded.getStreak().getStreakData().charAt(1))
                    .as("어제의 '1' 이 오른쪽으로 한 칸 이동한다")
                    .isEqualTo('1');
            assertThat(reloaded.getStreak().isSolvedToday()).as("오늘은 아직 미해결이다").isFalse();
        }

        @Test
        @DisplayName("어제 풀지 않았으면 현재 스트릭을 0 으로, 시작일을 오늘로 되돌린다")
        void resetsStreakWhenYesterdayNotSolved() {
            RatingV2 rating = ratingWithStreak("리셋", false, 5, 0);
            em.clear();

            ratingV2Repository.resetAllDailyScoreAndStreak(today);

            RatingV2 reloaded = ratingV2Repository.findById(rating.getId()).orElseThrow();
            assertThat(reloaded.getStreak().getCurrentStreak()).isZero();
            assertThat(reloaded.getStreak().getStartedAt()).isEqualTo(today);
        }

        @Test
        @DisplayName("일일 점수는 0 이 되고 총점은 그대로다")
        void clearsDailyScoreOnly() {
            RatingV2 rating = ratingWithStreak("점수", false, 0, 40);
            em.clear();

            ratingV2Repository.resetAllDailyScoreAndStreak(today);

            RatingV2 reloaded = ratingV2Repository.findById(rating.getId()).orElseThrow();
            assertThat(reloaded.getDailyScore()).isZero();
            assertThat(reloaded.getTotalScore()).isEqualTo(40);
        }

        @Test
        @DisplayName("기준일이 오늘로 갱신되고 데이터 길이는 365 자를 유지한다")
        void updatesBaseDateAndKeepsLength() {
            RatingV2 rating = ratingWithStreak("길이", true, 1, 0);
            em.clear();

            ratingV2Repository.resetAllDailyScoreAndStreak(today);

            RatingV2 reloaded = ratingV2Repository.findById(rating.getId()).orElseThrow();
            assertThat(reloaded.getStreak().getDataBasedAt()).isEqualTo(today);
            assertThat(reloaded.getStreak().getStreakData())
                    .as("맨 앞에 '0' 을 붙이고 뒤 한 글자를 버려 길이가 늘지 않는다")
                    .hasSize(365);
        }

        @Test
        @DisplayName("전 회원을 한 번에 처리한다")
        void appliesToEveryRating() {
            RatingV2 kept = ratingWithStreak("유지", true, 3, 10);
            RatingV2 reset = ratingWithStreak("리셋", false, 3, 10);
            em.clear();

            ratingV2Repository.resetAllDailyScoreAndStreak(today);

            assertThat(ratingV2Repository
                            .findById(kept.getId())
                            .orElseThrow()
                            .getStreak()
                            .getCurrentStreak())
                    .isEqualTo(3);
            assertThat(ratingV2Repository
                            .findById(reset.getId())
                            .orElseThrow()
                            .getStreak()
                            .getCurrentStreak())
                    .isZero();
        }
    }

    /**
     * 커서 왕복.
     *
     * <p><b>마이크로초로 잘라서 넣는 이유:</b> 커서 컬럼은 {@code timestamp(6) with time zone} 이라 저장 정밀도가 마이크로초다
     * (PostgreSQL·H2 동일). 반면 {@code OffsetDateTime.now()} 의 정밀도는 OS 를 탄다 — macOS 는 마이크로초까지지만 리눅스는
     * 나노초까지 준다. 자르지 않으면 CI(리눅스)에서만 DB 가 반올림한 값과 어긋나 깨진다.
     */
    @Test
    @DisplayName("커서는 저장·조회를 왕복해도 보존된다")
    void persistsCursor() {
        Member member = EntityPersister.member(em, "커서회원", Tier.GOLD_5, 0);
        RatingV2 rating = EntityPersister.ratingV2(em, member, Tier.GOLD_5, 0);
        var cursor = java.time.OffsetDateTime.now().minusHours(1).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        rating.advanceCursorTo(cursor);
        em.flush();
        em.clear();

        RatingV2 found = ratingV2Repository.findByMember(member).orElseThrow();

        assertThat(found.getStatsCursorAt()).isNotNull();
        assertThat(found.getStatsCursorAt().toInstant()).isEqualTo(cursor.toInstant());
    }
}
