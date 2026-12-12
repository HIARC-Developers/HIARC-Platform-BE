package com.hiarc.hiarc.domain.rating.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link StreakInfoDto} 단위 테스트.
 *
 * <p>06:00 초기화가 멈춘 뒤(#196)에도 스트릭 날짜가 오늘 기준으로 하루씩 밀리지 않고 데이터 기준일에 머무는지 본다.
 */
class StreakInfoDtoTest {

    @Test
    @DisplayName("스트릭 날짜는 오늘이 아니라 데이터 기준일에서 센다")
    void datesCountFromDataBasedAt() {
        LocalDate frozenAt = Rating.currentServiceDate().minusDays(5);
        Streak streak = Streak.createEmptyStreak();
        ReflectionTestUtils.setField(streak, "streakData", "101" + "0".repeat(362));
        ReflectionTestUtils.setField(streak, "dataBasedAt", frozenAt);
        ReflectionTestUtils.setField(streak, "startedAt", frozenAt);

        StreakInfoDto dto = StreakInfoDto.of(streak, null);

        assertThat(dto.today()).isEqualTo(Rating.currentServiceDate());
        assertThat(dto.streakData()).extracting(StreakDataDto::date).containsExactly(frozenAt, frozenAt.minusDays(2));
    }
}
