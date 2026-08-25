package com.hiarc.hiarc.domain.study.domain.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link WeeklyStatus} 도메인 VO 단위 테스트.
 *
 * <p>1~30 회차를 long 비트로 관리한다. 범위 밖 회차 업데이트는 {@link ErrorStatus#OUT_OF_RANGE_WEEK} 예외.
 */
class WeeklyStatusTest {

    @Nested
    @DisplayName("updateStatus() / getActiveCount()")
    class UpdateAndCount {

        @Test
        @DisplayName("생성 직후에는 활성 회차가 0이다")
        void createdEmpty() {
            assertThat(WeeklyStatus.create().getActiveCount()).isZero();
        }

        @Test
        @DisplayName("회차를 활성화하면 활성 카운트가 증가한다")
        void activateIncreasesCount() {
            WeeklyStatus status = WeeklyStatus.create();
            status.updateStatus(1, true);

            assertThat(status.isActive(1)).isTrue();
            assertThat(status.getActiveCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("여러 회차 활성화 시 카운트가 누적된다")
        void multipleActivations() {
            WeeklyStatus status = WeeklyStatus.create();
            status.updateStatus(1, true);
            status.updateStatus(5, true);
            status.updateStatus(30, true);

            assertThat(status.getActiveCount()).isEqualTo(3);
            assertThat(status.isActive(1)).isTrue();
            assertThat(status.isActive(5)).isTrue();
            assertThat(status.isActive(30)).isTrue();
        }

        @Test
        @DisplayName("활성 회차를 비활성화하면 카운트가 감소한다")
        void deactivateDecreasesCount() {
            WeeklyStatus status = WeeklyStatus.create();
            status.updateStatus(1, true);
            status.updateStatus(1, false);

            assertThat(status.isActive(1)).isFalse();
            assertThat(status.getActiveCount()).isZero();
        }

        @Test
        @DisplayName("이미 비활성인 회차를 비활성화해도 안전하다(멱등)")
        void deactivateAlreadyInactive() {
            WeeklyStatus status = WeeklyStatus.create();
            status.updateStatus(3, false);

            assertThat(status.getActiveCount()).isZero();
        }

        @Test
        @DisplayName("경계 회차 1과 30은 정상 처리된다")
        void boundaryRounds() {
            WeeklyStatus status = WeeklyStatus.create();
            status.updateStatus(1, true);
            status.updateStatus(30, true);

            assertThat(status.getActiveCount()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("범위 밖 회차")
    class OutOfRange {

        @Test
        @DisplayName("회차 0 업데이트는 OUT_OF_RANGE_WEEK 예외")
        void roundZeroThrows() {
            WeeklyStatus status = WeeklyStatus.create();

            assertThatThrownBy(() -> status.updateStatus(0, true))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        @Test
        @DisplayName("회차 31 업데이트는 OUT_OF_RANGE_WEEK 예외")
        void round31Throws() {
            WeeklyStatus status = WeeklyStatus.create();

            assertThatThrownBy(() -> status.updateStatus(31, true))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        @Test
        @DisplayName("음수 회차 업데이트는 OUT_OF_RANGE_WEEK 예외")
        void negativeRoundThrows() {
            WeeklyStatus status = WeeklyStatus.create();

            assertThatThrownBy(() -> status.updateStatus(-5, true))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        @Test
        @DisplayName("범위 밖 회차 조회는 예외 없이 false를 반환한다")
        void isActiveOutOfRangeReturnsFalse() {
            WeeklyStatus status = WeeklyStatus.create();

            assertThat(status.isActive(0)).isFalse();
            assertThat(status.isActive(31)).isFalse();
            assertThat(status.isActive(-1)).isFalse();
        }
    }

    @Nested
    @DisplayName("getStatusAsMap()")
    class GetStatusAsMap {

        @Test
        @DisplayName("요청한 회차만 활성 여부와 함께 매핑된다")
        void mapsRequestedRounds() {
            WeeklyStatus status = WeeklyStatus.create();
            status.updateStatus(1, true);
            status.updateStatus(3, true);

            assertThat(status.getStatusAsMap(List.of(1, 2, 3)))
                    .containsOnly(entry(1, true), entry(2, false), entry(3, true));
        }
    }
}
