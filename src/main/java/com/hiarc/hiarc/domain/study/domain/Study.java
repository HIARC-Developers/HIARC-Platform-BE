package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.vo.ScheduledDay;
import jakarta.persistence.*;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id")
    private Member instructor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id")
    private Semester semester;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "startDate", column = @Column(name = "study_start_date")),
        @AttributeOverride(name = "endDate", column = @Column(name = "study_end_date"))
    })
    private DateRange dateRange;

    @Embedded
    private ScheduledDay scheduledDay;

    private LocalTime startTime;

    private Boolean isOnline;

    private String lang;

    private String introduction;

    private Boolean isPublic;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "startDate", column = @Column(name = "recruitment_start_date")),
        @AttributeOverride(name = "endDate", column = @Column(name = "recruitment_end_date"))
    })
    private StudyRecruitment recruitment;

    @Builder.Default
    @OneToMany(mappedBy = "study", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Student> students = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "study", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Lecture> lectures = new ArrayList<>();

    public ActiveStatus getStudyStatus() {
        if (isPublic == null || !isPublic) {
            return ActiveStatus.PREPARING;
        }

        if (isBeforeRecruiting()) {
            return ActiveStatus.PRE_OPEN;
        }

        if (isRecruitingNow()) {
            return ActiveStatus.RECRUITING;
        }

        if (isAfterRecruiting() && dateRange.isRangeNow()) {
            return ActiveStatus.IN_PROGRESS;
        }

        return ActiveStatus.CLOSED;
    }

    public boolean isBeforeRecruiting() {
        return recruitment == null || recruitment.isBeforeRecruiting();
    }

    public boolean isRecruitingNow() {
        return recruitment != null && recruitment.isRecruitingNow();
    }

    public boolean isAfterRecruiting() {
        return recruitment != null && recruitment.isAfterRecruiting();
    }

    public List<DayOfWeek> getScheduledDays() {
        if (scheduledDay == null) {
            return new ArrayList<>();
        }
        return scheduledDay.getDaysOfWeek();
    }

    public boolean isScheduledAt(DayOfWeek dayOfWeek) {
        if (scheduledDay == null) {
            return false;
        }
        return scheduledDay.isScheduledAt(dayOfWeek);
    }

    public void updateInfo(
            LocalDate startDate,
            LocalDate endDate,
            ScheduledDay daysOfWeek,
            LocalTime startTime,
            Boolean isOnline,
            String lang,
            String introduction,
            LocalDate recruitmentStartAt,
            LocalDate recruitmentEndAt,
            String precaution,
            Boolean isPublic) {
        this.dateRange = new DateRange(startDate, endDate);
        this.scheduledDay = daysOfWeek;
        this.startTime = startTime;
        this.isOnline = isOnline;
        this.lang = lang;
        this.introduction = introduction;
        this.recruitment = new StudyRecruitment(precaution, recruitmentStartAt, recruitmentEndAt);
        this.isPublic = isPublic;
    }

    public void updateIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public void addMember(Student student) {
        this.students.add(student);
        student.setStudy(this);
    }

    public void removeMember(Student student) {
        this.students.remove(student);
        student.setStudy(null);
    }

    public void addLecture(Lecture lecture) {
        this.lectures.add(lecture);
        lecture.setStudy(this);
    }

    public void removeLecture(Lecture lecture) {
        this.lectures.remove(lecture);
        lecture.setStudy(null);
    }
}
