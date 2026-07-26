package com.hiarc.hiarc.domain.study.domain;

import jakarta.persistence.*;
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

    private Integer minProblemCount;

    private Boolean isUpdatable;

    @Builder
    private Assignment(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount, Boolean isUpdatable) {
        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.minProblemCount = minProblemCount;
        this.isUpdatable = isUpdatable;
    }

    public static Assignment create(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        return Assignment.builder()
                .requiredProblemUrl(requiredProblemUrl)
                .practiceProblemUrl(practiceProblemUrl)
                .minProblemCount(minProblemCount)
                .isUpdatable(true)
                .build();
    }

    public void updateDetails(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.minProblemCount = minProblemCount;
    }

    public boolean isUpdatable() {
        return isUpdatable != null && isUpdatable;
    }

    /** 과제 수정을 다시 허용한다. */
    public void openForUpdate() {
        this.isUpdatable = true;
    }

    /** 과제 수정을 잠근다 — 제출 채점 확정 등 이후 변경을 막을 때 사용. */
    public void lockUpdate() {
        this.isUpdatable = false;
    }
}
