package com.hiarc.hiarc.domain.study.domain;

import jakarta.persistence.*;
import jakarta.persistence.Entity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "assignment_id")
    private Long id;

    private int week; // 몇 주차 과제인지

    private String requiredProblemUrl;

    private String practiceProblemUrl;

    private int minProblemCount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    @Builder
    private Assignment(
            int week, String requiredProblemUrl, String practiceProblemUrl, int minProblemCount, Study study) {
        this.week = week;
        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.minProblemCount = minProblemCount;
        this.study = study;
    }

    public static Assignment create(
            int week, String requiredProblemUrl, String practiceProblemUrl, int minProblemCount, Study study) {
        return Assignment.builder()
                .week(week)
                .requiredProblemUrl(requiredProblemUrl)
                .practiceProblemUrl(practiceProblemUrl)
                .minProblemCount(minProblemCount)
                .study(study)
                .build();
    }

    public void updateDetails(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.minProblemCount = minProblemCount;
    }
}
