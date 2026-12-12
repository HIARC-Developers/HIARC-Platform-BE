package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link RatingV2} 엔티티 단위 테스트.
 *
 * <p>구 {@link Rating} 에서 이식한 동작(디비전 판정, 스트릭 임계)이 <b>같은 결과</b>를 내는지, 그리고 v2 에서 새로 생긴 커서 전진 규칙이 무엇인지를
 * 고정한다. 디비전 기대표는 {@link RatingTest#expectedDivision(Tier)} 을 재사용한다 — 두 엔티티가 표 하나에 함께 묶인다.
 */
class RatingV2Test {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 3, 2, 9, 0, 0, 0, ZoneOffset.ofHours(9));

    @Nested
    @DisplayName("createFor")
    class CreateFor {

        @Test
        @DisplayName("초기 상태는 UNRATED · DIV_3 · 점수 0 · 커서 null 이다")
        void initialState() {
            LegacyMember member = LegacyFixture.member("회원");

            RatingV2 rating = RatingV2.createFor(member);

            assertThat(rating.getMember()).isSameAs(member);
            assertThat(rating.getTier()).isEqualTo(Tier.UNRATED);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
            assertThat(rating.getTotalScore()).isZero();
            assertThat(rating.getDailyScore()).isZero();
            assertThat(rating.getStreak()).isNotNull();
            assertThat(rating.getStreak().getCurrentStreak()).isZero();
        }

        @Test
        @DisplayName("커서는 null 로 시작한다 — 첫 배치가 학기 시작부터 집계하라는 신호다")
        void cursorStartsNull() {
            assertThat(RatingV2.createFor(LegacyFixture.member("회원")).getStatsCursorAt())
                    .isNull();
        }
    }

    @Nested
    @DisplayName("updateTierAndDivision")
    class UpdateTierAndDivision {

        /** 32개 티어 전수. 구 {@link Rating} 과 <b>같은 표</b>를 쓴다 — 두 구현이 갈라지면 여기서 깨진다. */
        @ParameterizedTest(name = "{0} → 기대 디비전")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어에서 구 Rating 과 같은 디비전을 낸다")
        void sameDivisionAsLegacy(Tier tier) {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));

            rating.updateTierAndDivision(tier);

            assertThat(rating.getTier()).isEqualTo(tier);
            assertThat(rating.getDivision()).isEqualTo(RatingTest.expectedDivision(tier));
        }
    }

    @Nested
    @DisplayName("updateTierWithFrozenDivision")
    class UpdateTierWithFrozenDivision {

        @Test
        @DisplayName("티어는 갱신하되 디비전은 시즌 스냅샷 값으로 동결한다")
        void freezesDivisionToSeasonSnapshot() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));

            rating.updateTierWithFrozenDivision(Tier.RUBY_1, Division.DIV_3);

            assertThat(rating.getTier()).isEqualTo(Tier.RUBY_1);
            assertThat(rating.getDivision())
                    .as("디비전은 시즌 동안 바뀌면 안 된다 — 티어 기준이면 DIV_1 이 됐을 것이다")
                    .isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("스냅샷이 null 이면 기존 디비전을 유지한다 — NOT NULL 컬럼을 비우지 않는다")
        void keepsDivisionWhenSnapshotIsNull() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));

            rating.updateTierWithFrozenDivision(Tier.RUBY_1, null);

            assertThat(rating.getTier()).isEqualTo(Tier.RUBY_1);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
        }
    }

    @Nested
    @DisplayName("increaseScore")
    class IncreaseScore {

        @Test
        @DisplayName("dailyScore 와 totalScore 가 함께 증가한다")
        void bothScoresIncrease() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));

            rating.increaseScore(3);
            rating.increaseScore(4);

            assertThat(rating.getDailyScore()).isEqualTo(7);
            assertThat(rating.getTotalScore()).isEqualTo(7);
        }

        @Test
        @DisplayName("일일 임계에 도달하면 스트릭이 완성된다")
        void completesStreakAtThreshold() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));
            int threshold = rating.getRequireScoreForDailyStreak();

            rating.increaseScore(threshold);

            assertThat(rating.getStreak().isSolvedToday()).isTrue();
            assertThat(rating.getStreak().getCurrentStreak()).isEqualTo(1);
        }

        @Test
        @DisplayName("임계 미만이면 스트릭이 완성되지 않는다")
        void doesNotCompleteStreakBelowThreshold() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));
            int threshold = rating.getRequireScoreForDailyStreak();

            rating.increaseScore(threshold - 1);

            assertThat(rating.getStreak().isSolvedToday()).isFalse();
            assertThat(rating.getStreak().getCurrentStreak()).isZero();
        }
    }

    @Nested
    @DisplayName("getRequireScoreForDailyStreak")
    class RequireScoreForDailyStreak {

        /** 구 {@code Rating} 과 임계 3분기가 동일해야 한다. 티어별로 전수 비교한다. */
        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어에서 구 Rating 과 같은 임계값을 낸다")
        void sameThresholdAsLegacy(Tier tier) {
            RatingV2 v2 = RatingV2.createFor(LegacyFixture.member("회원"));
            v2.updateTierAndDivision(tier);

            Rating legacy = Rating.createEmptyRating();
            legacy.updateTierAndDivision(tier);

            assertThat(v2.getRequireScoreForDailyStreak()).isEqualTo(legacy.getRequireScoreForDailyStreak());
        }
    }

    @Nested
    @DisplayName("advanceCursorTo")
    class AdvanceCursorTo {

        @Test
        @DisplayName("null 커서는 주어진 시각으로 설정된다")
        void setsFromNull() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));

            rating.advanceCursorTo(T0);

            assertThat(rating.getStatsCursorAt()).isEqualTo(T0);
        }

        @Test
        @DisplayName("더 뒤 시각이면 전진한다")
        void advancesForward() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));
            rating.advanceCursorTo(T0);

            rating.advanceCursorTo(T0.plusDays(1));

            assertThat(rating.getStatsCursorAt()).isEqualTo(T0.plusDays(1));
        }

        @Test
        @DisplayName("더 앞 시각으로는 후퇴하지 않는다 — 같은 구간을 두 번 집계하지 않기 위한 방어다")
        void doesNotMoveBackward() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));
            rating.advanceCursorTo(T0);

            rating.advanceCursorTo(T0.minusDays(1));

            assertThat(rating.getStatsCursorAt()).isEqualTo(T0);
        }

        @Test
        @DisplayName("null 을 주면 커서가 그대로다")
        void ignoresNull() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));
            rating.advanceCursorTo(T0);

            rating.advanceCursorTo(null);

            assertThat(rating.getStatsCursorAt()).isEqualTo(T0);
        }

        @Test
        @DisplayName("오프셋이 달라도 같은 순간이면 전진하지 않는다")
        void comparesInstantsNotLocalFields() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));
            rating.advanceCursorTo(T0);

            rating.advanceCursorTo(T0.withOffsetSameInstant(ZoneOffset.UTC));

            assertThat(rating.getStatsCursorAt()).isEqualTo(T0);
        }
    }
}
