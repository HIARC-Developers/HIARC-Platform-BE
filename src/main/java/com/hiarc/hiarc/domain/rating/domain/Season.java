package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Season {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "season_id")
    private Long id;

    private String description;

    @Embedded
    private DateTimeRange dateTimeRange;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id")
    private Semester semester;

    @Builder(access = AccessLevel.PRIVATE)
    private Season(String description, DateTimeRange dateTimeRange, Semester semester) {
        this.description = description;
        this.dateTimeRange = dateTimeRange;
        this.semester = semester;
    }

    public static Season createSeason(String description, LocalDateTime start, LocalDateTime end, Semester semester) {
        return Season.builder()
                .description(description)
                .dateTimeRange(new DateTimeRange(start, end))
                .semester(semester)
                .build();
    }

    public void updateSeason(String description, LocalDateTime start, LocalDateTime end) {
        if (description != null && !description.isEmpty()) {
            this.description = description;
        }
        start = start != null ? start : this.dateTimeRange.getStartDateTime();
        end = end != null ? end : this.dateTimeRange.getEndDateTime();
        this.dateTimeRange = new DateTimeRange(start, end);
    }

    public ActiveStatus getSeasonStatus() {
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
