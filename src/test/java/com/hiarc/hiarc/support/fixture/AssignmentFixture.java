package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Assignment 테스트 픽스처.
 *
 * <p>과제 링크는 받은 그대로 저장하므로 URL 형태에 제약이 없다. 다만 실제 강사가 넣는 링크와 비슷하게 두어 테스트가 읽기 쉽도록 한다.
 */
public final class AssignmentFixture {

    public static final String REQUIRED_URL = "https://linearsolve.example/team/events?study=1&assignment=required";
    public static final String PRACTICE_URL = "https://linearsolve.example/team/events?study=1&assignment=practice";

    private AssignmentFixture() {}

    /** 기본 과제. 필수·연습 URL 이 모두 있고 수정 가능 상태다. */
    public static Assignment create() {
        return create(3);
    }

    public static Assignment create(int minProblemCount) {
        return Assignment.create(REQUIRED_URL, PRACTICE_URL, minProblemCount);
    }

    /**
     * 잠긴 과제({@code is_updatable = false}).
     *
     * <p>지금은 과제를 잠그는 코드가 없지만, 자동 채점이 있던 때 잠긴 행이 운영 DB 에 남아 있다. 공개 경로로는 만들 수 없어 리플렉션으로 재현한다.
     */
    public static Assignment locked() {
        Assignment assignment = create();
        ReflectionTestUtils.setField(assignment, "isUpdatable", false);
        return assignment;
    }
}
