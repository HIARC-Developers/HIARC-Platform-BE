package com.hiarc.hiarc.domain.rating.domain.vo;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.rating.domain.Tier;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link Solved} VO 단위 테스트.
 *
 * <p>{@code solvedData} 는 티어 레벨(0~30)별 4자리 카운트를 이어붙인 문자열이다. private builder 이므로 {@code createEmptySolved()}
 * 로 만든 뒤 {@link ReflectionTestUtils} 로 필드를 주입해 티어별 카운트를 구성한다.
 */
class SolvedTest {

    /** 지정한 티어별 카운트를 가진 Solved 를 만든다. */
    private Solved solvedWith(int totalSolved, Map<Tier, Integer> counts) {
        Solved solved = Solved.createEmptySolved();
        StringBuilder data = new StringBuilder("0000".repeat(31));
        counts.forEach((tier, count) -> {
            int begin = tier.getLevel() * 4;
            data.replace(begin, begin + 4, String.format("%04d", count));
        });
        ReflectionTestUtils.setField(solved, "solvedData", data.toString());
        ReflectionTestUtils.setField(solved, "totalSolved", totalSolved);
        return solved;
    }

    @Nested
    @DisplayName("createEmptySolved() / getSolvedCountOf()")
    class EmptyAndCount {

        @Test
        @DisplayName("빈 Solved는 총 해결 0, 모든 티어 카운트 0")
        void empty() {
            Solved solved = Solved.createEmptySolved();

            assertThat(solved.getTotalSolved()).isZero();
            assertThat(solved.getSolvedCountOf(Tier.BRONZE_5)).isZero();
            assertThat(solved.getSolvedCountOf(Tier.RUBY_1)).isZero();
        }

        @Test
        @DisplayName("특정 티어 카운트를 정확히 읽는다")
        void readsTierCount() {
            Solved solved = solvedWith(3, Map.of(Tier.BRONZE_5, 3));

            assertThat(solved.getSolvedCountOf(Tier.BRONZE_5)).isEqualTo(3);
            assertThat(solved.getSolvedCountOf(Tier.GOLD_5)).isZero();
        }
    }

    @Nested
    @DisplayName("calculateScoreDiff()")
    class CalculateScoreDiff {

        @Test
        @DisplayName("변화가 없으면 점수 차이는 0")
        void noChange() {
            Solved old = Solved.createEmptySolved();
            Solved current = Solved.createEmptySolved();

            assertThat(Solved.calculateScoreDiff(old, current)).isZero();
        }

        @Test
        @DisplayName("낮은 티어 증가분은 해당 티어 레이팅만큼 가산된다")
        void lowTierGain() {
            Solved old = Solved.createEmptySolved();
            Solved current = solvedWith(3, Map.of(Tier.BRONZE_5, 3));

            assertThat(Solved.calculateScoreDiff(old, current)).isEqualTo(3 * Tier.BRONZE_5.getTierRating());
        }

        @Test
        @DisplayName("높은 티어 증가분은 그 티어 레이팅으로 가산된다")
        void highTierGain() {
            Solved old = Solved.createEmptySolved();
            Solved current = solvedWith(2, Map.of(Tier.GOLD_5, 2));

            assertThat(Solved.calculateScoreDiff(old, current)).isEqualTo(2 * Tier.GOLD_5.getTierRating());
        }

        @Test
        @DisplayName("여러 티어가 함께 증가하면 각 티어 레이팅으로 합산된다")
        void multipleTiers() {
            Solved old = Solved.createEmptySolved();
            Solved current = solvedWith(2, Map.of(Tier.GOLD_5, 1, Tier.BRONZE_5, 1));

            int expected = Tier.GOLD_5.getTierRating() + Tier.BRONZE_5.getTierRating();
            assertThat(Solved.calculateScoreDiff(old, current)).isEqualTo(expected);
        }

        @Test
        @DisplayName("티어별 증가분 합이 총 증가분을 넘으면 총 증가분까지만 가산한다")
        void cappedByTotalDiff() {
            Solved old = Solved.createEmptySolved();
            // GOLD_5 카운트는 5 증가했지만 총 해결 증가분은 2 → 2개까지만 반영
            Solved current = solvedWith(2, Map.of(Tier.GOLD_5, 5));

            assertThat(Solved.calculateScoreDiff(old, current)).isEqualTo(2 * Tier.GOLD_5.getTierRating());
        }
    }
}
