package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.SolvedActivity.Kind;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** {@link SolvedProblemV3} 와 {@link SolvedActivity} 단위 테스트. */
class SolvedProblemV3Test {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 3, 2, 9, 0, 0, 0, ZoneOffset.ofHours(9));

    private static SolvedActivity solved(OffsetDateTime at) {
        return new SolvedActivity(Kind.SOLVED, 100L, at, 1000, "", 12, false, 1000);
    }

    @Nested
    @DisplayName("record")
    class Record {

        @Test
        @DisplayName("solved 이벤트의 문제 정보와 점수를 그대로 남긴다")
        void copiesActivity() {
            MemberV3 member = MemberFixture.regularNamed("회원");

            SolvedProblemV3 row = SolvedProblemV3.record(member, solved(T0), 28);

            assertThat(row.getMember()).isSameAs(member);
            assertThat(row.getProblemId()).isEqualTo(1000);
            assertThat(row.getSubId()).isEmpty();
            assertThat(row.getBojProblemId()).isEqualTo(1000);
            assertThat(row.getLevelAtSolve()).isEqualTo(12);
            assertThat(row.getGivesNoRating()).isFalse();
            assertThat(row.getSolvedAt()).isEqualTo(T0);
            assertThat(row.getFeedEventId()).isEqualTo(100L);
            assertThat(row.getPoints()).isEqualTo(28);
            assertThat(row.getUnsolvedAt()).isNull();
        }

        @Test
        @DisplayName("unsolved 이벤트로는 행을 만들지 않는다")
        void rejectsUnsolved() {
            SolvedActivity unsolved = new SolvedActivity(Kind.UNSOLVED, 1L, T0, 1000, "", 12, false, null);

            assertThatThrownBy(() -> SolvedProblemV3.record(MemberFixture.regularNamed("회원"), unsolved, 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("markUnsolved · markSolvedAgain")
    class Unsolved {

        @Test
        @DisplayName("취소 시각을 남기고, 다시 풀면 지운다")
        void marksAndClears() {
            SolvedProblemV3 row = SolvedProblemV3.record(MemberFixture.regularNamed("회원"), solved(T0), 28);

            row.markUnsolved(T0.plusDays(1));
            assertThat(row.getUnsolvedAt()).isEqualTo(T0.plusDays(1));

            row.markSolvedAgain(T0.plusDays(2));
            assertThat(row.getUnsolvedAt()).isNull();
            assertThat(row.getPoints()).as("점수는 처음 넣은 값 그대로다").isEqualTo(28);
        }

        @Test
        @DisplayName("원장의 풀이보다 앞선 취소는 무시한다")
        void ignoresUnsolveBeforeSolve() {
            SolvedProblemV3 row = SolvedProblemV3.record(MemberFixture.regularNamed("회원"), solved(T0), 28);

            row.markUnsolved(T0.minusMinutes(1));

            assertThat(row.getUnsolvedAt()).isNull();
        }

        @Test
        @DisplayName("취소보다 앞선 풀이로는 표시를 지우지 않는다")
        void ignoresSolveBeforeUnsolve() {
            SolvedProblemV3 row = SolvedProblemV3.record(MemberFixture.regularNamed("회원"), solved(T0), 28);
            row.markUnsolved(T0.plusDays(1));

            row.markSolvedAgain(T0.plusHours(1));

            assertThat(row.getUnsolvedAt()).isEqualTo(T0.plusDays(1));
        }
    }

    @Nested
    @DisplayName("SolvedActivity")
    class Activity {

        @Test
        @DisplayName("subId 가 null 이면 빈 문자열이다 — 원장 유니크 키의 기본값과 맞춘다")
        void nullSubIdBecomesEmpty() {
            SolvedActivity activity = new SolvedActivity(Kind.SOLVED, 1L, T0, 1000, null, 3, false, 1000);

            assertThat(activity.subId()).isEmpty();
            assertThat(activity.problemKey()).isEqualTo(new SolvedProblemKey(1000, ""));
        }

        @Test
        @DisplayName("문제 난이도는 0~30 만 받는다 — Master(31)는 사용자 티어에만 있다")
        void rejectsLevelOutOfRange() {
            assertThatThrownBy(() -> new SolvedActivity(Kind.SOLVED, 1L, T0, 1000, "", 31, false, 1000))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new SolvedActivity(Kind.SOLVED, 1L, T0, 1000, "", -1, false, 1000))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
