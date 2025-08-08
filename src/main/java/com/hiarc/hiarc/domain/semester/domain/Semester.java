package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.*;

@Getter
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA를 위해 기본 생성자는 열어두되, 무분별한 생성을 막기 위해 protected로 설정
public class Semester {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "semester_id")
    private Long id;

    private Integer semesterYear;

    private SemesterType semesterType;

    // Todo: startDate, endDate 중복 제거
    @Column(name = "semester_start_date")
    private LocalDate startDate;

    @Column(name = "semester_end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    private ActiveStatus semesterStatus;

    @Embedded
    private SemesterRecruitment recruitment;

    // 정적 팩토리 메서드는 그대로 유지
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

    public void update(
            Integer semesterYear,
            SemesterType semesterType,
            LocalDate startDate,
            LocalDate endDate,
            ActiveStatus semesterStatus) {
        this.semesterYear = semesterYear;
        this.semesterType = semesterType;
        this.startDate = startDate;
        this.endDate = endDate;
        this.semesterStatus = semesterStatus;
    }
}
