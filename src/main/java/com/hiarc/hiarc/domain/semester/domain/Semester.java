package com.hiarc.hiarc.domain.semester.domain;

import static com.hiarc.hiarc.domain.semester.domain.SemesterType.FIRST;
import static com.hiarc.hiarc.domain.semester.domain.SemesterType.SECOND;

import com.hiarc.hiarc.domain.common.BaseEntity;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.Year;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA를 위해 기본 생성자는 열어두되, 무분별한 생성을 막기 위해 protected로 설정
public class Semester extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "semester_id")
    private Long id;

    private Integer semesterYear;

    @Enumerated(EnumType.STRING)
    private SemesterType semesterType;

    @Enumerated(EnumType.STRING)
    private ActiveStatus semesterStatus;

    @Embedded
    private SemesterRecruitment recruitment;

    @Builder(access = AccessLevel.PRIVATE)
    private Semester(Integer semesterYear, SemesterType semesterType) {
        this.semesterYear = semesterYear;
        this.semesterType = semesterType;
    }

    public static Semester createSemester(Integer semesterYear, SemesterType semesterType) {
        Semester semester = Semester.builder()
                .semesterYear(semesterYear)
                .semesterType(semesterType)
                .build();
        semester.initializeStatusByDate();
        return semester;
    }

    /** 학기 기간과 오늘 날짜로 초기 상태를 결정한다 — 과거: CLOSED, 미래: PREPARING, 현재: IN_PROGRESS. */
    private void initializeStatusByDate() {
        if (semesterYear == null || semesterType == null) {
            return;
        }
        if (getEndDate().isBefore(LocalDate.now())) {
            close();
        } else if (getStartDate().isAfter(LocalDate.now())) {
            prepare();
        } else {
            start();
        }
    }

    public static Semester createNextSemester(Semester semester) {
        Integer semesterYear = semester.getSemesterYear();
        SemesterType semesterType = semester.getSemesterType();
        Integer nextYear = semesterType == SECOND ? semesterYear + 1 : semesterYear;
        SemesterType nextSemesterType = semesterType == SECOND ? FIRST : SECOND;
        return Semester.builder()
                .semesterYear(nextYear)
                .semesterType(nextSemesterType)
                .build();
    }

    public LocalDate getStartDate() {
        if (semesterType == SemesterType.FIRST) {
            return LocalDate.of(semesterYear, 3, 1);
        } else {
            return LocalDate.of(semesterYear, 9, 1);
        }
    }

    public LocalDate getEndDate() {
        if (semesterType == SemesterType.FIRST) {
            return LocalDate.of(semesterYear, 8, 31);
        } else {
            return Year.of(semesterYear + 1).atMonth(2).atEndOfMonth(); // 윤년 고려
        }
    }

    public void updateRecruitment(SemesterRecruitment recruitment) {
        this.recruitment = recruitment;
    }

    public void update(Integer semesterYear, SemesterType semesterType, ActiveStatus semesterStatus) {
        this.semesterYear = semesterYear;
        this.semesterType = semesterType;
        this.semesterStatus = semesterStatus;
    }

    public boolean isRecruitingNow() {
        return recruitment != null && recruitment.isRecruitingNow();
    }

    // 학기 상태를 CLOSED로 변경
    public void close() {
        this.semesterStatus = ActiveStatus.CLOSED;
    }

    // 학기 상태를 IN_PROGRESS로 변경
    public void start() {
        this.semesterStatus = ActiveStatus.IN_PROGRESS;
    }

    // 학기 상태를 PREPARING으로 변경
    public void prepare() {
        this.semesterStatus = ActiveStatus.PREPARING;
    }

    public String getName() {
        if (this.semesterYear == null || this.semesterType == null) {
            return "unknown";
        }

        String typeString;
        switch (this.semesterType) {
            case FIRST:
                typeString = "1학기";
                break;
            case SECOND:
                typeString = "2학기";
                break;
            default:
                typeString = "";
                break;
        }

        return String.format("%d-%s", this.semesterYear, typeString).trim();
    }
}
