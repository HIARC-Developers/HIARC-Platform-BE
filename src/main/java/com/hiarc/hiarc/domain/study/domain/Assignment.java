package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.study.application.support.AssignmentUrlParser;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 스터디 회차의 과제. {@code lecture} 테이블에 인라인되는 값 객체다.
 *
 * <p>URL 과 <b>파싱된 LinearSolve 과제 ID 를 함께</b> 들고 있다. URL 은 스터디장이 복사해 등록하는 운영 플로우와 화면 표시를 위해 남기고, 채점은
 * ID 로 한다. 파싱을 <b>등록 시점에 1회</b> 하는 것이 핵심이다 — 채점은 {@code @Async} 경로라 거기서 파싱에 실패하면 아무에게도 알려지지 않는다.
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assignment {

    private String requiredProblemUrl;

    private String practiceProblemUrl;

    /** {@link #requiredProblemUrl} 에서 파싱한 LinearSolve 과제 ID. V11 이전에 등록된 과제는 null 이다. */
    private String requiredAssignmentId;

    /** {@link #practiceProblemUrl} 에서 파싱한 LinearSolve 과제 ID. V11 이전에 등록된 과제는 null 이다. */
    private String practiceAssignmentId;

    private Integer minProblemCount;

    private Boolean isUpdatable;

    @Builder
    private Assignment(
            String requiredProblemUrl,
            String practiceProblemUrl,
            String requiredAssignmentId,
            String practiceAssignmentId,
            int minProblemCount,
            Boolean isUpdatable) {
        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.requiredAssignmentId = requiredAssignmentId;
        this.practiceAssignmentId = practiceAssignmentId;
        this.minProblemCount = minProblemCount;
        this.isUpdatable = isUpdatable;
    }

    /**
     * 과제를 만든다. 두 URL 을 즉시 파싱하므로 <b>잘못된 URL 은 등록 시점에 400</b> 으로 거부된다.
     *
     * @throws com.hiarc.hiarc.global.common.exception.GeneralException 어느 URL 이든 과제 ID 를 뽑을 수 없을 때
     */
    public static Assignment create(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        return Assignment.builder()
                .requiredProblemUrl(requiredProblemUrl)
                .practiceProblemUrl(practiceProblemUrl)
                .requiredAssignmentId(AssignmentUrlParser.parse(requiredProblemUrl))
                .practiceAssignmentId(AssignmentUrlParser.parse(practiceProblemUrl))
                .minProblemCount(minProblemCount)
                .isUpdatable(true)
                .build();
    }

    /**
     * 과제 내용을 갱신한다. 파싱된 과제 ID 도 함께 바뀐다 — URL 만 갈아 끼우고 ID 를 두면 새 URL 로 옛 과제를 채점하게 된다.
     *
     * <p>파싱을 먼저 끝낸 뒤에 대입한다. 잘못된 URL 이 들어와도 <b>이 객체는 갱신 전 상태 그대로</b> 남는다.
     *
     * @throws com.hiarc.hiarc.global.common.exception.GeneralException 어느 URL 이든 과제 ID 를 뽑을 수 없을 때
     */
    public void updateDetails(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {
        String parsedRequiredId = AssignmentUrlParser.parse(requiredProblemUrl);
        String parsedPracticeId = AssignmentUrlParser.parse(practiceProblemUrl);

        this.requiredProblemUrl = requiredProblemUrl;
        this.practiceProblemUrl = practiceProblemUrl;
        this.requiredAssignmentId = parsedRequiredId;
        this.practiceAssignmentId = parsedPracticeId;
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
