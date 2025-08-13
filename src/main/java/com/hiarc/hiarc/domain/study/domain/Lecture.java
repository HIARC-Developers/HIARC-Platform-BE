package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.vo.time.TimeRange;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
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

    private LocalDateTime assignmentDeadline;

    private String attendanceCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    @Embedded
    private Assignment assignment;

    @Builder
    private Lecture(
            Integer round,
            String title,
            String description,
            LocalDate date,
            TimeRange timeRange,
            LocalDateTime assignmentDeadline,
            String attendanceCode,
            Study study,
            Assignment assignment) {
        this.round = round;
        this.title = title;
        this.description = description;
        this.date = date;
        this.timeRange = timeRange;
        this.assignmentDeadline = assignmentDeadline;
        this.attendanceCode = attendanceCode;
        this.study = study;
        this.assignment = assignment;
    }

    /*
        public static Lecture create(AnnouncementCreateUpdateRequest request) {
            return Lecture.builder()
                    .round(request.lectureRound())
                    .title(request.title())
                    .
        }
    */

    public static Lecture create(
            Integer round,
            String title,
            String description,
            LocalDate date,
            TimeRange timeRange,
            LocalDateTime assignmentDeadline,
            String attendanceCode,
            Study study,
            Assignment assignment) {
        return Lecture.builder()
                .round(round)
                .title(title)
                .description(description)
                .date(date)
                .timeRange(timeRange)
                .assignmentDeadline(assignmentDeadline)
                .attendanceCode(attendanceCode)
                .study(study)
                .assignment(assignment)
                .build();
    }

    public boolean isAssignmentExist() {
        return assignment != null;
    }

    public void updateAssignment(Assignment assignment) {
        this.assignment = assignment;
    }

    public void removeAssignment() {
        this.assignment = null;
    }

    public void setStudy(Study study) {
        this.study = study;
    }
}
