package com.hiarc.hiarc.domain.rating.domain.vo;

import com.hiarc.hiarc.domain.rating.domain.ServiceDate;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.*;
import lombok.*;

@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Streak {

    @Column(length = 365)
    private String streakData;

    private LocalDate dataBasedAt; // 스트릭 데이터 기준 최신일자. (아직 갱신 안되었을 수 있으므로)

    private Integer currentStreak;

    private LocalDate startedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private Streak(String streakData, LocalDate dataBasedAt, Integer currentStreak, LocalDate startedAt) {
        this.streakData = streakData;
        this.dataBasedAt = dataBasedAt;
        this.currentStreak = currentStreak;
        this.startedAt = startedAt;
    }

    public static Streak createEmptyStreak() {
        return Streak.builder()
                .streakData("0".repeat(365))
                .dataBasedAt(ServiceDate.current())
                .currentStreak(0)
                .startedAt(ServiceDate.current())
                .build();
    }

    public void completeDailyStreak() {
        if (isSolvedToday()) {
            return;
        }
        currentStreak++;
        streakData = "1" + streakData.substring(1, 365);
    }

    /** 데이터 기준일({@code dataBasedAt})의 풀이 여부. {@code streakData} 의 첫 글자가 기준일에 해당 */
    public boolean isSolvedToday() {
        return streakData.charAt(0) == '1';
    }

    /**
     * 그 날짜에 풀었는지. 데이터 기준일이 그 날짜일 때만 첫 글자를 본다.
     *
     * <p>06:00 초기화가 멈춘 뒤(#196)에는 기준일이 전환일에 머물러 있어, 전환일에 푼 사람을 날마다 오늘 푼 것으로 세지 않게 한다.
     */
    public boolean isSolvedOn(LocalDate day) {
        return day.equals(dataBasedAt) && isSolvedToday();
    }
}
