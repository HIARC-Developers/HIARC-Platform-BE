package com.hiarc.hiarc.domain.rating.application.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerTierDto;
import com.hiarc.hiarc.global.linearsolve.dto.ProblemTierStat;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link SolvedStatsScorer} 단위 테스트.
 *
 * <p>구 {@code SolvedTest} 가 검증하던 것 중 v2 에서 유효한 부분이 이리로 온다. 다만 <b>클램프는 이식되지 않았다</b> — 난이도가 고정이라 방어가
 * 불필요하다(§3.4). 그래서 여기에는 대응 테스트가 없다.
 */
class SolvedStatsScorerTest {

    private static ProblemTierStat stat(int level, int solved) {
        return new ProblemTierStat(new PartnerTierDto(level, "label", null), solved);
    }

    private static UserSolvedStats stats(int totalSolved, ProblemTierStat... problemStats) {
        return new UserSolvedStats(totalSolved, List.of(problemStats));
    }

    @Nested
    @DisplayName("합산")
    class Summation {

        @Test
        @DisplayName("단일 티어는 티어 레이팅 × 푼 개수다")
        void singleTier() {
            // GOLD_5 = level 11, tierRating 12
            int score = SolvedStatsScorer.score(stats(2, stat(11, 2)));

            assertThat(score).isEqualTo(Tier.GOLD_5.getTierRating() * 2);
        }

        @Test
        @DisplayName("sparse 배열 — 응답에 담긴 티어만 더한다")
        void sparseArray() {
            // 구 Solved 인코딩은 31개 슬롯을 모두 요구했다. LinearSolve 는 실제로 푼 티어만 준다.
            int score = SolvedStatsScorer.score(stats(6, stat(1, 3), stat(13, 2), stat(30, 1)));

            assertThat(score)
                    .isEqualTo(Tier.BRONZE_5.getTierRating() * 3
                            + Tier.GOLD_3.getTierRating() * 2
                            + Tier.RUBY_1.getTierRating() * 1);
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(value = Tier.class, names = "MASTER", mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("문제 난이도의 모든 티어 레벨이 해당 티어 레이팅으로 환산된다 (Master 는 사용자 티어 전용)")
        void everyTierLevelMaps(Tier tier) {
            int score = SolvedStatsScorer.score(stats(1, stat(tier.getLevel(), 1)));

            assertThat(score).isEqualTo(tier.getTierRating());
        }

        @Test
        @DisplayName("같은 티어가 두 번 담겨 있으면 둘 다 더한다")
        void duplicateTierEntriesAreBothCounted() {
            // 명세는 티어당 1행을 전제하지만, 그렇지 않더라도 조용히 하나를 버리지 않는다.
            int score = SolvedStatsScorer.score(stats(3, stat(11, 1), stat(11, 2)));

            assertThat(score).isEqualTo(Tier.GOLD_5.getTierRating() * 3);
        }

        @Test
        @DisplayName("푼 개수가 0 이면 점수도 0 이다")
        void zeroSolved() {
            assertThat(SolvedStatsScorer.score(stats(0, stat(11, 0)))).isZero();
        }
    }

    @Nested
    @DisplayName("비어 있는 입력은 0")
    class EmptyInput {

        @Test
        @DisplayName("problemStats 가 빈 배열이면 0")
        void emptyList() {
            assertThat(SolvedStatsScorer.score(new UserSolvedStats(0, Collections.emptyList())))
                    .isZero();
        }

        @Test
        @DisplayName("problemStats 가 null 이면 0 — breakdown 을 생략한 응답 형태다")
        void nullList() {
            assertThat(SolvedStatsScorer.score(new UserSolvedStats(0, null))).isZero();
        }

        @Test
        @DisplayName("stats 자체가 null 이면 0 — '이 기간에 푼 문제가 없다' 와 같은 뜻이다")
        void nullStats() {
            assertThat(SolvedStatsScorer.score(null)).isZero();
        }
    }

    @Nested
    @DisplayName("total_solved 와 problem_stats 가 어긋나는 경우")
    class Discrepancy {

        @Test
        @DisplayName("합산 기준은 언제나 problem_stats 다")
        void problemStatsWins() {
            // total_solved 는 99 라고 주장하지만 티어별 분해는 2문제뿐이다.
            int score = SolvedStatsScorer.score(stats(99, stat(11, 2)));

            assertThat(score)
                    .as("티어를 모르면 점수를 낼 수 없다 — total_solved 로 보정하지 않는다")
                    .isEqualTo(Tier.GOLD_5.getTierRating() * 2);
        }

        @Test
        @DisplayName("total_solved 가 0 이어도 problem_stats 가 있으면 점수가 난다")
        void scoresEvenWhenTotalSolvedIsZero() {
            assertThat(SolvedStatsScorer.score(stats(0, stat(11, 2)))).isPositive();
        }
    }

    @Nested
    @DisplayName("명세와 어긋나는 응답은 드러낸다")
    class SpecDrift {

        @Test
        @DisplayName("Tier 체계에 없는 level 이면 TIER_LEVEL_INVALID — 조용히 0 으로 만들지 않는다")
        void unknownLevelThrows() {
            assertThatThrownBy(() -> SolvedStatsScorer.score(stats(1, stat(32, 1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.TIER_LEVEL_INVALID);
        }

        @Test
        @DisplayName("문제 난이도에 Master(31)는 없다 — 사용자 티어 전용 값이 오면 TIER_LEVEL_INVALID")
        void masterLevelIsNotAProblemLevel() {
            assertThatThrownBy(() -> SolvedStatsScorer.score(stats(1, stat(31, 1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.TIER_LEVEL_INVALID);
        }

        @Test
        @DisplayName("level 이 null 이면 스키마 불일치")
        void nullLevelThrows() {
            UserSolvedStats input = stats(1, new ProblemTierStat(new PartnerTierDto(null, "label", null), 1));

            assertThatThrownBy(() -> SolvedStatsScorer.score(input))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
        }

        @Test
        @DisplayName("tier 가 통째로 null 이면 스키마 불일치")
        void nullTierThrows() {
            UserSolvedStats input = stats(1, new ProblemTierStat(null, 1));

            assertThatThrownBy(() -> SolvedStatsScorer.score(input))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
        }

        @Test
        @DisplayName("solved 가 null 이면 스키마 불일치")
        void nullSolvedThrows() {
            UserSolvedStats input = stats(1, new ProblemTierStat(new PartnerTierDto(11, "Gold V", null), null));

            assertThatThrownBy(() -> SolvedStatsScorer.score(input))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
        }

        @Test
        @DisplayName("배열 원소가 null 이면 스키마 불일치")
        void nullElementThrows() {
            List<ProblemTierStat> withNull = new ArrayList<>();
            withNull.add(null);
            UserSolvedStats input = new UserSolvedStats(1, withNull);

            assertThatThrownBy(() -> SolvedStatsScorer.score(input))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
        }
    }
}
