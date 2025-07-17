package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.Recruitment;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Semester {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "semester_id")
    private Long id;

    private Integer semesterYear;

    @Enumerated(EnumType.STRING)
    private SemesterType semesterType;

    @Embedded
    private ActiveStatus semesterStatus;

    @Embedded
    private Recruitment recruitment;
}
