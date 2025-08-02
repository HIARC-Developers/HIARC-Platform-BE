package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Semester {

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
    private Semester(
            Integer semesterYear,
            SemesterType semesterType,
            ActiveStatus activeStatus,
            SemesterRecruitment recruitment) {
        this.semesterYear = semesterYear;
        this.semesterType = semesterType;
        this.semesterStatus = activeStatus;
        this.recruitment = recruitment;
    }

    public static Semester createEmptySemester() {
        return Semester.builder()
                .recruitment(SemesterRecruitment.createEmptyRecruitment())
                .build();
    }

    public static Semester createSemester(Integer semesterYear, SemesterType semesterType) {
        return Semester.builder()
                .semesterYear(semesterYear)
                .semesterType(semesterType)
                .recruitment(SemesterRecruitment.createEmptyRecruitment())
                .build();
    }

    public void updateRecruitment(SemesterRecruitment recruitment) {
        this.recruitment = recruitment;
    }
}
