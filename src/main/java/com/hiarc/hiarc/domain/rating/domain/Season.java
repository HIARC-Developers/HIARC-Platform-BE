package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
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

    public boolean isInProgress() {
        return dateTimeRange != null && dateTimeRange.isRangeNow();
    }
}
