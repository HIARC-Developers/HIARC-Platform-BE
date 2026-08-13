package com.hiarc.hiarc.domain.study.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.AssignmentFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link Assignment} 단위 테스트.
 *
 * <p>핵심은 <b>URL 파싱 시점</b>이다. 예전에는 과제 URL 을 아무 검증 없이 저장했고, 문제가 있어도 채점({@code @Async}) 시점에야 드러났다 — 거기서
 * 난 예외는 아무에게도 도달하지 않는다. 이제는 등록 시점에 파싱하므로 잘못된 URL 이 <b>400 으로 즉시</b> 거부된다.
 *
 * <p>StudyAsyncServiceTest 에 있던 {@code passesNullUrlsThrough}(검증 없음을 고정하던 특성화 테스트)의 대체다.
 */
class AssignmentTest {

    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("URL 을 저장하면서 과제 ID 를 함께 파싱해 둔다")
        void parsesBothAssignmentIds() {
            Assignment assignment = AssignmentFixture.create();

            assertThat(assignment.getRequiredProblemUrl()).isEqualTo(AssignmentFixture.REQUIRED_URL);
            assertThat(assignment.getPracticeProblemUrl()).isEqualTo(AssignmentFixture.PRACTICE_URL);
            assertThat(assignment.getRequiredAssignmentId()).isEqualTo(AssignmentFixture.REQUIRED_ASSIGNMENT_ID);
            assertThat(assignment.getPracticeAssignmentId()).isEqualTo(AssignmentFixture.PRACTICE_ASSIGNMENT_ID);
        }

        @Test
        @DisplayName("새 과제는 수정 가능 상태다")
        void isUpdatableOnCreation() {
            assertThat(AssignmentFixture.create().isUpdatable()).isTrue();
        }

        @Test
        @DisplayName("URL 이 null 이면 만들 수 없다 — 예전에는 그대로 통과했다")
        void rejectsNullUrls() {
            assertCreateFails(null, null);
        }

        @Test
        @DisplayName("필수 URL 이 과제 ID 를 담고 있지 않으면 만들 수 없다")
        void rejectsRequiredUrlWithoutAssignmentId() {
            assertCreateFails("https://linearsolve.example/team/events?study=1", AssignmentFixture.PRACTICE_URL);
        }

        @Test
        @DisplayName("연습 URL 이 과제 ID 를 담고 있지 않으면 만들 수 없다")
        void rejectsPracticeUrlWithoutAssignmentId() {
            assertCreateFails(AssignmentFixture.REQUIRED_URL, "https://linearsolve.example/team/events");
        }

        private void assertCreateFails(String requiredUrl, String practiceUrl) {
            assertThatThrownBy(() -> Assignment.create(requiredUrl, practiceUrl, 3))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_ASSIGNMENT_URL);
        }
    }

    @Nested
    @DisplayName("수정 잠금")
    class UpdateLock {

        @Test
        @DisplayName("lockUpdate() 하면 수정 불가, openForUpdate() 하면 다시 가능하다")
        void lockAndReopen() {
            Assignment assignment = AssignmentFixture.locked();
            assertThat(assignment.isUpdatable()).isFalse();

            assignment.openForUpdate();

            assertThat(assignment.isUpdatable()).isTrue();
        }
    }
}
