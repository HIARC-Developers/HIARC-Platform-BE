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
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Study {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "study_id")
    private Long id;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id")
    private Member instructor;

    private Boolean isGroupStudy;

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

    @OneToMany(mappedBy = "study", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Student> students = new ArrayList<>();

    @OneToMany(mappedBy = "study", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Lecture> lectures = new ArrayList<>();

    @Builder(access = AccessLevel.PRIVATE)
    private Study(
            String name,
            Member instructor,
            Boolean isGroupStudy,
            Semester semester,
            DateRange dateRange,
            ScheduledDay scheduledDay,
            LocalTime startTime,
            Boolean isOnline,
            String lang,
            String introduction,
            StudyRecruitment recruitment,
            Boolean isPublic) {
        this.name = name;
        this.instructor = instructor;
        this.isGroupStudy = isGroupStudy;
        this.semester = semester;
        this.dateRange = dateRange;
        this.scheduledDay = scheduledDay;
        this.startTime = startTime;
        this.isOnline = isOnline;
        this.lang = lang;
        this.introduction = introduction;
        this.recruitment = recruitment;
        this.isPublic = isPublic;
    }

    public static Study createStudy(
            String name,
            Member instructor,
            Boolean isGroupStudy,
            Semester semester,
            DateRange dateRange,
            ScheduledDay scheduledDay,
            LocalTime startTime,
            Boolean isOnline,
            String lang,
            String introduction,
            StudyRecruitment recruitment,
            Boolean isPublic) {
        return Study.builder()
                .name(name)
                .instructor(instructor)
                .isGroupStudy(isGroupStudy)
                .semester(semester)
                .dateRange(dateRange)
                .scheduledDay(scheduledDay)
                .startTime(startTime)
                .isOnline(isOnline)
                .lang(lang)
                .introduction(introduction)
                .recruitment(recruitment)
                .isPublic(isPublic)
                .build();
    }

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

        if (isAfterRecruiting() && !dateRange.isAfterRange()) {
            return ActiveStatus.IN_PROGRESS;
        }

        return ActiveStatus.CLOSED;
    }

    public boolean isGroupStudy() {
        return isGroupStudy != null && isGroupStudy;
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

        if (startDate != null || endDate != null) {
            LocalDate newStartDate =
                    startDate != null ? startDate : (this.dateRange != null ? this.dateRange.getStartDate() : null);
            LocalDate newEndDate =
                    endDate != null ? endDate : (this.dateRange != null ? this.dateRange.getEndDate() : null);
            this.dateRange = new DateRange(newStartDate, newEndDate);
        }

        if (daysOfWeek != null) {
            this.scheduledDay = daysOfWeek;
        }

        if (startTime != null) {
            this.startTime = startTime;
        }

        if (isOnline != null) {
            this.isOnline = isOnline;
        }

        if (lang != null) {
            this.lang = lang;
        }

        if (introduction != null) {
            this.introduction = introduction;
        }

        if (recruitmentStartAt != null || recruitmentEndAt != null || precaution != null) {
            LocalDate newRecruitmentStartAt = recruitmentStartAt != null
                    ? recruitmentStartAt
                    : (this.recruitment != null ? this.recruitment.getStartDate() : null);
            LocalDate newRecruitmentEndAt = recruitmentEndAt != null
                    ? recruitmentEndAt
                    : (this.recruitment != null ? this.recruitment.getEndDate() : null);
            String newPrecaution = precaution != null
                    ? precaution
                    : (this.recruitment != null ? this.recruitment.getPrecaution() : null);

            this.recruitment = new StudyRecruitment(newPrecaution, newRecruitmentStartAt, newRecruitmentEndAt);
        }

        if (isPublic != null) {
            this.isPublic = isPublic;
        }
    }

    public void updateIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public void addMember(Student student) {
        this.students.add(student);
        student.assignTo(this);
    }

    public void removeMember(Student student) {
        this.students.remove(student);
        student.assignTo(null);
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
