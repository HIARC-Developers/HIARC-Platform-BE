package com.hiarc.hiarc.domain.announcement.domain;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.*;

import com.hiarc.hiarc.domain.common.BaseEntity;
import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PROTECTED)
public class Announcement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "announcement_id")
    private Long id;

    private String title;

    private String place;

    private LocalDateTime scheduleStartAt;

    private LocalDateTime scheduleEndAt;

    @Column(length = 3000)
    private String content;

    @Enumerated(EnumType.STRING)
    private AnnouncementType announcementType;

    @Embedded
    private ApplicationForm applicationForm;

    private Boolean isPublic;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id")
    private Semester semester;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lecture_id")
    private Lecture lecture;

    /** 전환 전 작성자(구 회원, 구 감사 컬럼 {@code created_member_id}). 표시에만 쓰고 이 엔티티로는 쓰지 않는다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_member_id", insertable = false, updatable = false)
    private LegacyMember legacyCreatedBy;

    @Builder(access = AccessLevel.PRIVATE)
    private Announcement(
            String title,
            String place,
            LocalDateTime scheduleStartAt,
            LocalDateTime scheduleEndAt,
            String content,
            AnnouncementType announcementType,
            ApplicationForm applicationForm,
            Boolean isPublic,
            Semester semester,
            Study study,
            Lecture lecture) {
        this.title = title;
        this.place = place;
        this.scheduleStartAt = scheduleStartAt;
        this.scheduleEndAt = scheduleEndAt;
        this.content = content;
        this.announcementType = announcementType;
        this.applicationForm = applicationForm;
        this.isPublic = isPublic;
        this.semester = semester;
        this.study = study;
        this.lecture = lecture;
    }

    /**
     * 일반 공지
     * ADMIN 전용
     */
    public static Announcement createCommonAnnouncement(
            String title,
            String place,
            LocalDateTime scheduleStartAt,
            LocalDateTime scheduleEndAt,
            String content,
            AnnouncementType announcementType,
            String applicationUrl,
            LocalDate applicationStartAt,
            LocalDate applicationEndAt,
            Boolean isPublic,
            Semester semester) {
        ApplicationForm applicationForm = applicationUrl != null
                ? ApplicationForm.from(applicationUrl, applicationStartAt, applicationEndAt)
                : null;
        return Announcement.builder()
                .title(title)
                .place(place)
                .scheduleStartAt(scheduleStartAt)
                .scheduleEndAt(scheduleEndAt)
                .content(content)
                .announcementType(announcementType)
                .applicationForm(applicationForm)
                .isPublic(isPublic)
                .semester(semester)
                .build();
    }

    /**
     * 회차 없는 스터디 공지
     * INSTRUCTOR, ADMIN 전용
     */
    public static Announcement createStudyAnnouncement(
            String title,
            String place,
            LocalDateTime scheduleStartAt,
            LocalDateTime scheduleEndAt,
            String content,
            Boolean isPublic,
            Semester semester,
            Study study) {
        return Announcement.builder()
                .title(title)
                .place(place)
                .scheduleStartAt(scheduleStartAt)
                .scheduleEndAt(scheduleEndAt)
                .content(content)
                .announcementType(STUDY)
                .isPublic(isPublic)
                .semester(semester)
                .study(study)
                .build();
    }

    /**
     * 회차 있는 스터디 공지
     * INSTRUCTOR, ADMIN 전용
     */
    public static Announcement createLectureAnnouncement(
            String title,
            String place,
            LocalDateTime scheduleStartAt,
            LocalDateTime scheduleEndAt,
            String content,
            Boolean isPublic,
            Semester semester,
            Study study,
            Lecture lecture) {
        return Announcement.builder()
                .title(title)
                .place(place)
                .scheduleStartAt(scheduleStartAt)
                .scheduleEndAt(scheduleEndAt)
                .content(content)
                .announcementType(STUDY)
                .isPublic(isPublic)
                .semester(semester)
                .study(study)
                .lecture(lecture)
                .build();
    }

    /** 화면에 보여 줄 작성자. 새 회원이 없으면 전환 전 작성자를 쓰고, 그때 회원 번호는 비운다. */
    public MemberDisplay displayAuthor() {
        return MemberDisplay.of(getCreatedBy(), legacyCreatedBy);
    }

    public boolean hasApplicationForm() {
        return this.applicationForm != null;
    }

    public void updateCommonDetails(
            String title,
            String place,
            LocalDateTime scheduleStartAt,
            LocalDateTime scheduleEndAt,
            String content,
            AnnouncementType announcementType,
            Boolean isPublic) {
        if (title != null) this.title = title;
        if (place != null) this.place = place;
        if (scheduleStartAt != null) this.scheduleStartAt = scheduleStartAt;
        if (scheduleEndAt != null) this.scheduleEndAt = scheduleEndAt;
        if (content != null) this.content = content;
        if (announcementType != null) this.announcementType = announcementType;
        if (isPublic != null) this.isPublic = isPublic;
    }

    public void updateApplicationForm(String applicationUrl, LocalDate applicationStartAt, LocalDate applicationEndAt) {
        if (applicationUrl == null && applicationStartAt == null && applicationEndAt == null) {
            this.applicationForm = null;
        }
        if (this.hasApplicationForm()) {
            applicationUrl = applicationUrl != null ? applicationUrl : this.applicationForm.getApplicationUrl();
            applicationStartAt = applicationStartAt != null
                    ? applicationStartAt
                    : this.applicationForm.getDateRange().getStartDate();
            applicationEndAt = applicationEndAt != null
                    ? applicationEndAt
                    : this.applicationForm.getDateRange().getEndDate();
        }
        this.applicationForm = ApplicationForm.from(applicationUrl, applicationStartAt, applicationEndAt);
    }

    public boolean isStudyAnnouncement() {
        return this.announcementType == STUDY && this.study != null;
    }

    public boolean isLectureAnnouncement() {
        return this.isStudyAnnouncement() && this.lecture != null;
    }

    public void updateStudy(Study study) {
        this.study = study;
        if (study == null) return;
        this.semester = study.getSemester();
    }

    public void updateLecture(Lecture lecture) {
        this.updateStudy(lecture.getStudy());
        this.lecture = lecture;
    }

    public void updateSemester(Semester semester) {
        this.semester = semester;
    }

    public void publish() {
        this.isPublic = true;
    }

    public void unpublish() {
        this.isPublic = false;
    }
}
