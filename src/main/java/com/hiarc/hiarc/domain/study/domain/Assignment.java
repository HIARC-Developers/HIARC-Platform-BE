package com.hiarc.hiarc.domain.study.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code lecture} 테이블에 인라인되는 값 객체. 문제 링크는 형식을 해석하지 않고 받은 그대로 저장.
 * 수강생의 과제 달성은 강사가 수강생 상태 수정 API 로 직접 표시
 */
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

    /** 자동 채점이 있던 때 잠긴 과제({@code is_updatable = false})의 재등록용 잠금 해제. 지금은 과제를 잠그는 코드 없음 */
    public void openForUpdate() {
        this.isUpdatable = true;
    }
}
