package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import jakarta.persistence.*;
import lombok.AccessLevel;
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

    public boolean isInProgress() {
        return dateTimeRange != null && dateTimeRange.isRangeNow();
    }
}
