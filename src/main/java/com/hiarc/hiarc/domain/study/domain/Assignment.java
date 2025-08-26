package com.hiarc.hiarc.domain.study.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assignment {

    private String requiredProblemUrl;

    private String practiceProblemUrl;

    private int minProblemCount;

    private LocalDateTime deadline; // ✅ 마감 기한 포함

    @Builder
    private Assignment(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.minProblemCount = minProblemCount;
    }

    public static Assignment create(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        return Assignment.builder()
                .requiredProblemUrl(requiredProblemUrl)
                .practiceProblemUrl(practiceProblemUrl)
                .minProblemCount(minProblemCount)
                .build();
    }

    public void updateDetails(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.minProblemCount = minProblemCount;
    }
}
