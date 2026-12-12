package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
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

    /** 강사. #196 이후 개설한 스터디만 채워진다. 전환 전 스터디의 강사는 {@code instructor_id}(구 회원)에 남아 있다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_v3_id")
    private MemberV3 instructor;

    /** 전환 전 강사(구 회원). 표시에만 쓰고 이 엔티티로는 쓰지 않는다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id", insertable = false, updatable = false)
    private LegacyMember legacyInstructor;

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
            MemberV3 instructor,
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
            MemberV3 instructor,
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

    /**
     * 이 회원이 강사인가. 회원 번호로 비교한다.
     *
     * <p>전환 전 스터디는 {@code instructor} 가 비어 있어 누구와도 같지 않다. 엔티티 {@code equals} 는 영속성 컨텍스트 안의 동일성이라 프록시와
     * 실제 객체를 다르게 볼 수 있어 쓰지 않는다.
     */
    public boolean isInstructedBy(MemberV3 member) {
        if (instructor == null || member == null) {
            return false;
        }
        if (instructor == member) {
            return true;
        }
        return instructor.getId() != null && instructor.getId().equals(member.getId());
    }

    /** 화면에 보여 줄 강사. 새 회원이 없으면 전환 전 강사를 쓰고, 그때 회원 번호는 비운다. */
    public MemberDisplay displayInstructor() {
        return MemberDisplay.of(instructor, legacyInstructor);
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
}
