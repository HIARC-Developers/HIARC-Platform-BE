package com.hiarc.hiarc.domain.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.support.fixture.AssignmentFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link Assignment} 단위 테스트.
 *
 * <p>과제 링크는 해석하지 않고 받은 그대로 저장한다. 링크 형식을 검사하지 않으므로 어떤 문자열이든 그대로 남아야 한다.
 */
class AssignmentTest {

    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("URL 과 최소 문제 수를 받은 그대로 저장한다")
        void storesUrlsAsGiven() {
            Assignment assignment = AssignmentFixture.create();

            assertThat(assignment.getRequiredProblemUrl()).isEqualTo(AssignmentFixture.REQUIRED_URL);
            assertThat(assignment.getPracticeProblemUrl()).isEqualTo(AssignmentFixture.PRACTICE_URL);
            assertThat(assignment.getMinProblemCount()).isEqualTo(3);
        }

        @Test
        @DisplayName("링크 형식을 검사하지 않는다. 어느 사이트 링크든 저장된다")
        void acceptsAnyLinkFormat() {
            Assignment assignment = Assignment.create("https://www.acmicpc.net/workbook/view/1", "아무 문자열", 2);

            assertThat(assignment.getRequiredProblemUrl()).isEqualTo("https://www.acmicpc.net/workbook/view/1");
            assertThat(assignment.getPracticeProblemUrl()).isEqualTo("아무 문자열");
        }

        @Test
        @DisplayName("새 과제는 수정 가능 상태다")
        void isUpdatableOnCreation() {
            assertThat(AssignmentFixture.create().isUpdatable()).isTrue();
        }
    }

    @Nested
    @DisplayName("updateDetails()")
    class UpdateDetails {

        @Test
        @DisplayName("URL 과 최소 문제 수를 새 값으로 바꾼다")
        void replacesAllFields() {
            Assignment assignment = AssignmentFixture.create();

            assignment.updateDetails("https://new/required", "https://new/practice", 5);

            assertThat(assignment.getRequiredProblemUrl()).isEqualTo("https://new/required");
            assertThat(assignment.getPracticeProblemUrl()).isEqualTo("https://new/practice");
            assertThat(assignment.getMinProblemCount()).isEqualTo(5);
        }
    }

    @Nested
    @DisplayName("수정 잠금")
    class UpdateLock {

        @Test
        @DisplayName("예전에 잠긴 과제도 openForUpdate() 하면 다시 수정 가능하다")
        void reopensLegacyLockedAssignment() {
            Assignment assignment = AssignmentFixture.locked();
            assertThat(assignment.isUpdatable()).isFalse();

            assignment.openForUpdate();

            assertThat(assignment.isUpdatable()).isTrue();
        }
    }
}
