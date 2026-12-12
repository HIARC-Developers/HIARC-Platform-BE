package com.hiarc.hiarc.domain.study.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 스터디 회차의 과제. {@code lecture} 테이블에 인라인되는 값 객체다.
 *
 * <p>강사가 등록한 문제 링크를 <b>받은 그대로</b> 저장한다. 링크 형식은 해석하지 않는다. 수강생의 과제 달성은 강사가 수강생 상태 수정
 * API 로 직접 표시한다.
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

    /**
     * 과제 수정을 다시 허용한다.
     *
     * <p>과제를 잠그는 코드는 이제 없다. 자동 채점이 있던 때 잠긴 과제({@code is_updatable = false})가 DB 에 남아 있어서 재등록할 때 이
     * 메서드로 잠금을 푼다.
     */
    public void openForUpdate() {
        this.isUpdatable = true;
    }
}
