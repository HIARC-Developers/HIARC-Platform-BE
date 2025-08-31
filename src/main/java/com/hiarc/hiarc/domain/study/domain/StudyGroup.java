package com.hiarc.hiarc.domain.study.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "study_group_id")
    private Long id;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    @Builder(access = AccessLevel.PRIVATE)
    private StudyGroup(String name, Study study) {
        this.name = name;
        this.study = study;
    }

    public static StudyGroup createStudyGroup(String name, Study study) {
        return StudyGroup.builder().name(name).study(study).build();
    }

    public void updateGroupName(String name) {
        this.name = name == null ? this.name : name;
    }
}
