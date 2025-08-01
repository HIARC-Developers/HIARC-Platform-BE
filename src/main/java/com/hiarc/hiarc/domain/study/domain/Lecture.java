package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.vo.time.TimeRange;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Lecture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "lecture_id")
    private Long id;

    private Integer round;

    private String title;

    private String description;

    private LocalDate date;

    @Embedded
    private TimeRange timeRange;

    private Boolean isAssignmentExist;

    private LocalDateTime assignmentDeadline;

    private String assignmentCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;
}
