package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Random;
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

    private Boolean isPublic;

    private String title;

    @Embedded
    private DateTimeRange dateTimeRange;

    // Todo: assignment에 포함되도록 리팩토링하면 좋을듯
    private LocalDateTime assignmentDeadline;

    private String attendanceCode;

    private LocalDateTime attendanceDeadline;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    @Embedded
    private Assignment assignment;

    @Builder
    private Lecture(
            Integer round,
            Boolean isPublic,
            String title,
            DateTimeRange dateTimeRange,
            LocalDateTime assignmentDeadline,
            Study study,
            Assignment assignment) {
        this.round = round;
        this.isPublic = isPublic;
        this.title = title;
        this.dateTimeRange = dateTimeRange;
        this.assignmentDeadline = assignmentDeadline;
        this.study = study;
        this.assignment = assignment;
    }

    public static Lecture create(
            Integer round, Boolean isPublic, String title, LocalDateTime startAt, LocalDateTime endAt, Study study) {
        return Lecture.builder()
                .round(round)
                .isPublic(isPublic)
                .title(title)
                .dateTimeRange(new DateTimeRange(startAt, endAt))
                .study(study)
                .build();
    }

    public void startAttendance() {
        attendanceCode = String.format("%06d", new Random().nextInt(1_000_000));
        attendanceDeadline = LocalDateTime.now().plusMinutes(10);
    }

    public void updateIsPublic(boolean isPublic) {
        this.isPublic = isPublic;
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

    public void updateTitleAndDateTime(String title, LocalDateTime startAt, LocalDateTime endAt) {
        if (title != null) this.title = title;
        if (startAt != null || endAt != null) {
            this.dateTimeRange = new DateTimeRange(
                    startAt != null ? startAt : this.dateTimeRange.getStartDateTime(),
                    endAt != null ? endAt : this.dateTimeRange.getEndDateTime());
        }
    }
}
