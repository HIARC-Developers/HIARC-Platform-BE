package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Assignment 테스트 픽스처.
 *
 * <p>{@link Assignment#create} 가 URL 을 <b>등록 시점에 파싱</b>하므로, 과제를 만들려면 실제 LinearSolve URL 형태가 필요하다. 예전처럼
 * {@code "req"} 같은 아무 문자열을 넘길 수 없다 — 그게 이 픽스처가 생긴 이유다.
 */
public final class AssignmentFixture {

    public static final String REQUIRED_ASSIGNMENT_ID = "11111111-1111-1111-1111-111111111111";
    public static final String PRACTICE_ASSIGNMENT_ID = "22222222-2222-2222-2222-222222222222";

    public static final String REQUIRED_URL =
            "https://linearsolve.example/team/events?study=1&assignment=" + REQUIRED_ASSIGNMENT_ID;
    public static final String PRACTICE_URL =
            "https://linearsolve.example/team/events?study=1&assignment=" + PRACTICE_ASSIGNMENT_ID;

    private AssignmentFixture() {}

    /** 기본 과제 — 필수·연습 URL 이 모두 정상이고 수정 가능 상태다. */
    public static Assignment create() {
        return create(3);
    }

    public static Assignment create(int minProblemCount) {
        return Assignment.create(REQUIRED_URL, PRACTICE_URL, minProblemCount);
    }

    /**
     * V11 이전에 등록된 과제 — URL 은 있지만 파싱된 과제 ID 가 없다.
     *
     * <p>마이그레이션이 기존 행을 백필하지 않으므로 운영 DB 에 실제로 존재하는 상태다. {@link Assignment#create} 로는 만들 수 없어(등록 시점에
     * 파싱한다) 리플렉션으로 재현한다.
     */
    public static Assignment withoutAssignmentIds() {
        Assignment assignment = create();
        ReflectionTestUtils.setField(assignment, "requiredAssignmentId", null);
        ReflectionTestUtils.setField(assignment, "practiceAssignmentId", null);
        return assignment;
    }

    /** 채점이 끝나 잠긴 과제. */
    public static Assignment locked() {
        Assignment assignment = create();
        assignment.lockUpdate();
        return assignment;
    }
}
