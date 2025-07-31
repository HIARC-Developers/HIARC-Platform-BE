package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.Recruitment;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.common.vo.time.TimeRange;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import jakarta.persistence.*;
import java.time.DayOfWeek;
import lombok.*;

@Getter
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Study {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "study_id")
    private Long id;

    private String name;

    private String introduction;

    private Integer totalRound;

    @Embedded
    private DateRange dateRange;

    @Embedded
    private TimeRange timeRange;

    @Enumerated(EnumType.STRING)
    private DayOfWeek dayOfWeek;

    @Setter
    @Enumerated(EnumType.STRING)
    private ActiveStatus studyStatus;

    @Enumerated(EnumType.STRING)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    private StudyFormat studyFormat;

    @Embedded
    private Recruitment recruitment;

    @ManyToOne(fetch = FetchType.LAZY)
    private Semester semester;

    public void startRecruitment() {
        if (this.recruitment != null) {
            this.recruitment = this.recruitment.withRecruiting(true);
        }
    }
}
