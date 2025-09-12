package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_id")
    private Long id;

    private String description;

    private Integer scoreMultiplier;

    @Embedded
    private DateTimeRange dateTimeRange;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    private Season season;

    @Builder(access = AccessLevel.PRIVATE)
    private Event(String description, Integer scoreMultiplier, DateTimeRange dateTimeRange, Season season) {
        this.description = description;
        this.scoreMultiplier = scoreMultiplier;
        this.dateTimeRange = dateTimeRange;
        this.season = season;
    }

    public static Event createEvent(
            String description, Integer scoreMultiplier, LocalDateTime start, LocalDateTime end, Season season) {
        return Event.builder()
                .description(description)
                .scoreMultiplier(scoreMultiplier)
                .dateTimeRange(new DateTimeRange(start, end))
                .season(season)
                .build();
    }

    public void updateEvent(String description, Integer scoreMultiplier, LocalDateTime start, LocalDateTime end) {
        if (description != null && !description.isEmpty()) {
            this.description = description;
        }
        if (scoreMultiplier != null) {
            this.scoreMultiplier = scoreMultiplier;
        }
        start = start != null ? start : this.dateTimeRange.getStartDateTime();
        end = end != null ? end : this.dateTimeRange.getEndDateTime();
        this.dateTimeRange = new DateTimeRange(start, end);
    }

    public ActiveStatus getEventStatus() {
        if (dateTimeRange.isBeforeRange()) {
            return ActiveStatus.PREPARING;
        } else if (dateTimeRange.isRangeNow()) {
            return ActiveStatus.IN_PROGRESS;
        } else {
            return ActiveStatus.CLOSED;
        }
    }

    public boolean isInProgress() {
        return dateTimeRange != null && dateTimeRange.isRangeNow();
    }
}
