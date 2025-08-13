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

    private Integer totalRound;

    @Setter
    @Enumerated(EnumType.STRING)
    private ActiveStatus studyStatus;

    @Enumerated(EnumType.STRING)
    private Difficulty difficulty;

    @Embedded
    private StudyRecruitment recruitment;

    @Builder.Default
    @OneToMany(mappedBy = "study", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Student> students = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "study", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Lecture> lectures = new ArrayList<>();

    public void startRecruitment() {
        if (this.recruitment != null) {
            this.recruitment = this.recruitment.withRecruiting(true);
        }
    }

    public boolean isRecruitingNow() {
        return recruitment != null && recruitment.isRecruitingNow();
    }

    public void updateInfo(String name, String lang, String introduction, Integer totalRound, Difficulty difficulty) {
        this.name = name;
        this.lang = lang;
        this.introduction = introduction;
        this.totalRound = totalRound;
        this.difficulty = difficulty;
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
