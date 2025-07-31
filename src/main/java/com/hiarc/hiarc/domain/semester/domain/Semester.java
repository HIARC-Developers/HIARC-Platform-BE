package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.Recruitment;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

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
    private Recruitment recruitment;
}
