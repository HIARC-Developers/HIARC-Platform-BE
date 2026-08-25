package com.hiarc.hiarc.domain.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link StudyRecruitment} 도메인 VO 단위 테스트.
 *
 * <p>모집 상태 판단은 내부에서 {@code LocalDate.now()} 를 직접 호출하므로 오늘 기준 상대 날짜로 경계를 구성한다.
 */
class StudyRecruitmentTest {

    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final LocalDate TOMORROW = TODAY.plusDays(1);

    private StudyRecruitment recruitment(LocalDate start, LocalDate end) {
        return new StudyRecruitment("주의사항", start, end);
    }

    @Nested
    @DisplayName("isBeforeRecruiting()")
    class IsBeforeRecruiting {

        @Test
        @DisplayName("모집 시작일이 미래이면 모집 전이다")
        void startInFuture_returnsTrue() {
            assertThat(recruitment(TOMORROW, TOMORROW.plusDays(7)).isBeforeRecruiting())
                    .isTrue();
        }

        @Test
        @DisplayName("모집 시작일이 오늘이면 모집 전이 아니다")
        void startToday_returnsFalse() {
            assertThat(recruitment(TODAY, TOMORROW).isBeforeRecruiting()).isFalse();
        }

        @Test
        @DisplayName("모집 시작일이 과거이면 모집 전이 아니다")
        void startInPast_returnsFalse() {
            assertThat(recruitment(YESTERDAY, TOMORROW).isBeforeRecruiting()).isFalse();
        }

        @Test
        @DisplayName("모집 시작일이 null이면 모집 전이 아니다")
        void startNull_returnsFalse() {
            assertThat(recruitment(null, TOMORROW).isBeforeRecruiting()).isFalse();
        }
    }

    @Nested
    @DisplayName("isRecruitingNow()")
    class IsRecruitingNow {

        @Test
        @DisplayName("오늘이 모집 구간 내부이면 true")
        void nowInside_returnsTrue() {
            assertThat(recruitment(YESTERDAY, TOMORROW).isRecruitingNow()).isTrue();
        }

        @Test
        @DisplayName("오늘이 모집 시작일과 같으면 true(시작 경계 포함)")
        void nowAtStart_returnsTrue() {
            assertThat(recruitment(TODAY, TOMORROW).isRecruitingNow()).isTrue();
        }

        @Test
        @DisplayName("오늘이 모집 종료일과 같으면 true(종료 경계 포함)")
        void nowAtEnd_returnsTrue() {
            assertThat(recruitment(YESTERDAY, TODAY).isRecruitingNow()).isTrue();
        }

        @Test
        @DisplayName("오늘이 모집 시작 전이면 false")
        void nowBeforeStart_returnsFalse() {
            assertThat(recruitment(TOMORROW, TOMORROW.plusDays(3)).isRecruitingNow())
                    .isFalse();
        }

        @Test
        @DisplayName("오늘이 모집 종료 후이면 false")
        void nowAfterEnd_returnsFalse() {
            assertThat(recruitment(YESTERDAY.minusDays(3), YESTERDAY).isRecruitingNow())
                    .isFalse();
        }

        @Test
        @DisplayName("모집 시작일이 null이면 false")
        void startNull_returnsFalse() {
            assertThat(recruitment(null, TOMORROW).isRecruitingNow()).isFalse();
        }

        @Test
        @DisplayName("모집 종료일이 null이면 false")
        void endNull_returnsFalse() {
            assertThat(recruitment(YESTERDAY, null).isRecruitingNow()).isFalse();
        }
    }

    @Nested
    @DisplayName("isAfterRecruiting()")
    class IsAfterRecruiting {

        @Test
        @DisplayName("모집 종료일이 과거이면 이미 마감이다")
        void endInPast_returnsTrue() {
            assertThat(recruitment(YESTERDAY.minusDays(3), YESTERDAY).isAfterRecruiting())
                    .isTrue();
        }

        @Test
        @DisplayName("모집 종료일이 오늘이면 마감이 아니다(경계 포함)")
        void endToday_returnsFalse() {
            assertThat(recruitment(YESTERDAY, TODAY).isAfterRecruiting()).isFalse();
        }

        @Test
        @DisplayName("모집 종료일이 미래이면 마감이 아니다")
        void endInFuture_returnsFalse() {
            assertThat(recruitment(YESTERDAY, TOMORROW).isAfterRecruiting()).isFalse();
        }

        @Test
        @DisplayName("모집 종료일이 null이면 마감이 아니다")
        void endNull_returnsFalse() {
            assertThat(recruitment(YESTERDAY, null).isAfterRecruiting()).isFalse();
        }
    }
}
