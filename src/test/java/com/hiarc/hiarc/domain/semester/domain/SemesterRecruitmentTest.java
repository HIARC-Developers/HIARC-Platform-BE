package com.hiarc.hiarc.domain.semester.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link SemesterRecruitment} 임베디드 VO 단위 테스트.
 *
 * <p>모집중 판단과 부분 갱신(설명 null 유지, 기간 교체) 로직을 검증한다.
 */
class SemesterRecruitmentTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Nested
    @DisplayName("isRecruitingNow()")
    class IsRecruitingNow {

        @Test
        @DisplayName("모집 기간이 오늘을 포함하면 모집중이다")
        void withinRange_true() {
            SemesterRecruitment recruitment =
                    SemesterRecruitment.createSemesterRecruitment(new DateRange(TODAY.minusDays(1), TODAY.plusDays(1)));

            assertThat(recruitment.isRecruitingNow()).isTrue();
        }

        @Test
        @DisplayName("빈 모집 정보는 모집중이 아니다")
        void emptyRecruitment_false() {
            SemesterRecruitment recruitment = SemesterRecruitment.createEmptySemesterRecruitment();

            assertThat(recruitment.isRecruitingNow()).isFalse();
        }
    }

    @Nested
    @DisplayName("update()")
    class Update {

        @Test
        @DisplayName("설명 갱신 시 null 인자는 기존 값을 유지한다")
        void updateDescriptions_nullKeepsExisting() {
            SemesterRecruitment recruitment = SemesterRecruitment.createSemesterRecruitment(
                    "일반 설명", "군휴학 설명", "인사말", new DateRange(TODAY, TODAY.plusDays(3)));

            recruitment.update(null, "새 군휴학 설명", null);

            assertThat(recruitment.getGeneralDescription()).isEqualTo("일반 설명");
            assertThat(recruitment.getMilitaryDescription()).isEqualTo("새 군휴학 설명");
            assertThat(recruitment.getGreetingDescription()).isEqualTo("인사말");
        }

        @Test
        @DisplayName("기간을 null로 갱신하면 빈 기간으로 대체되어 모집중이 아니게 된다")
        void updateDateRange_nullReplacesWithEmpty() {
            SemesterRecruitment recruitment =
                    SemesterRecruitment.createSemesterRecruitment(new DateRange(TODAY.minusDays(1), TODAY.plusDays(1)));
            assertThat(recruitment.isRecruitingNow()).isTrue();

            recruitment.update((DateRange) null);

            assertThat(recruitment.getDateRange()).isNotNull();
            assertThat(recruitment.isRecruitingNow()).isFalse();
        }

        @Test
        @DisplayName("새 기간으로 갱신하면 모집 여부가 갱신된다")
        void updateDateRange_replaces() {
            SemesterRecruitment recruitment = SemesterRecruitment.createEmptySemesterRecruitment();

            recruitment.update(new DateRange(TODAY.minusDays(1), TODAY.plusDays(1)));

            assertThat(recruitment.isRecruitingNow()).isTrue();
        }
    }
}
