package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import org.springframework.test.util.ReflectionTestUtils;

/** 과제 링크는 받은 그대로 저장되어 URL 형식 제약 없음 */
public final class AssignmentFixture {

    public static final String REQUIRED_URL = "https://assignment.example/events?study=1&assignment=required";
    public static final String PRACTICE_URL = "https://assignment.example/events?study=1&assignment=practice";

    private AssignmentFixture() {}

    /** 필수·연습 URL 이 모두 있고 수정 가능한 기본 과제 */
    public static Assignment create() {
        return create(3);
    }

    public static Assignment create(int minProblemCount) {
        return Assignment.create(REQUIRED_URL, PRACTICE_URL, minProblemCount);
    }

    /**
     * 잠긴 과제({@code is_updatable = false}). 지금은 잠그는 코드가 없지만 자동 채점 시절 잠긴 행이 운영 DB 에 남아 있어 재현.
     * 공개 경로로는 만들 수 없어 리플렉션 사용
     */
    public static Assignment locked() {
        Assignment assignment = create();
        ReflectionTestUtils.setField(assignment, "isUpdatable", false);
        return assignment;
    }
}
