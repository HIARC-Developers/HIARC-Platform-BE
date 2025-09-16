package com.hiarc.hiarc.domain.rating.domain.vo;

import com.hiarc.hiarc.domain.rating.domain.Rating;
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
                .dataBasedAt(Rating.currentServiceDate())
                .currentStreak(0)
                .startedAt(Rating.currentServiceDate())
                .build();
    }

    public void completeDailyStreak() {
        //        if (!this.dataBasedAt.equals(Rating.currentServiceDate())) {
        //            this.advanceOneDay();
        //        }
        if (isSolvedToday()) {
            return;
        }
        currentStreak++;
        streakData = "1" + streakData.substring(1, 365);
    }

    public boolean isSolvedToday() {
        return streakData.charAt(0) == '1';
    }

    public void advanceOneDay() {
        boolean yesterdaySolved = streakData.charAt(0) == '1';

        // 어제 안풀었었다면 startedAt 오늘로 갱신, currentStreak 0으로 초기화.
        if (!yesterdaySolved) {
            currentStreak = 0;
            startedAt = Rating.currentServiceDate();
        }

        // streakData 오른쪽으로 쉬프트.
        streakData = "0" + streakData.substring(0, 364);

        // 기준일 갱신
        dataBasedAt = Rating.currentServiceDate();
    }
}
