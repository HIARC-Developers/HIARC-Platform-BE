package com.hiarc.hiarc.domain.study.application.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@link AssignmentUrlParser} 단위 테스트.
 *
 * <p>UUID 형태를 강제하지 않는다는 결정(파서 Javadoc 참고)을 테스트로도 고정한다 — 명세가 초안이라 값 형식이 흔들려도 등록이 막히면 안 된다.
 */
class AssignmentUrlParserTest {

    private static final String ASSIGNMENT_ID = "6a1f2c3d-4e5b-6789-abcd-ef0123456789";

    @Nested
    @DisplayName("정상 파싱")
    class Success {

        @Test
        @DisplayName("스터디 과제 URL 은 assignment 값을 돌려준다")
        void studyAssignment() {
            String url = "https://linearsolve.example/team/events?study=42&assignment=" + ASSIGNMENT_ID;

            assertThat(AssignmentUrlParser.parse(url)).isEqualTo(ASSIGNMENT_ID);
        }

        @Test
        @DisplayName("팀 이벤트 URL 은 event 값을 돌려준다")
        void teamEvent() {
            String url = "https://linearsolve.example/team/events?event=" + ASSIGNMENT_ID;

            assertThat(AssignmentUrlParser.parse(url)).isEqualTo(ASSIGNMENT_ID);
        }

        @Test
        @DisplayName("쿼리 파라미터 순서가 달라도 파싱된다")
        void parameterOrderDoesNotMatter() {
            String url = "https://linearsolve.example/team/events?assignment=" + ASSIGNMENT_ID + "&study=42";

            assertThat(AssignmentUrlParser.parse(url)).isEqualTo(ASSIGNMENT_ID);
        }

        @Test
        @DisplayName("인코딩된 값은 디코드해서 돌려준다")
        void decodesEncodedValue() {
            String url = "https://linearsolve.example/team/events?assignment=a%20b%3Dc";

            assertThat(AssignmentUrlParser.parse(url)).isEqualTo("a b=c");
        }

        @Test
        @DisplayName("assignment 와 event 가 함께 있으면 assignment 가 우선한다")
        void assignmentWins() {
            String url = "https://linearsolve.example/team/events?event=other&assignment=" + ASSIGNMENT_ID;

            assertThat(AssignmentUrlParser.parse(url)).isEqualTo(ASSIGNMENT_ID);
        }

        @Test
        @DisplayName("호스트·스킴은 검증하지 않는다 — 개발·운영 도메인이 다를 수 있다")
        void doesNotValidateHost() {
            assertThat(AssignmentUrlParser.parse("/team/events?assignment=" + ASSIGNMENT_ID))
                    .isEqualTo(ASSIGNMENT_ID);
        }

        @Test
        @DisplayName("UUID 가 아닌 값도 통과시킨다 — 명세가 초안(v0.4)이다")
        void doesNotEnforceUuid() {
            assertThat(AssignmentUrlParser.parse("https://linearsolve.example/team/events?assignment=abc-123"))
                    .isEqualTo("abc-123");
        }
    }

    @Nested
    @DisplayName("파싱 실패")
    class Failure {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("null·빈 문자열은 INVALID_BOJ_PRACTICE_URL 이다")
        void nullOrBlank(String url) {
            assertParseFails(url);
        }

        @Test
        @DisplayName("assignment·event 중 어느 것도 없으면 실패한다")
        void noKnownParameter() {
            assertParseFails("https://linearsolve.example/team/events?study=42");
        }

        @Test
        @DisplayName("쿼리 문자열 자체가 없으면 실패한다")
        void noQueryString() {
            assertParseFails("https://linearsolve.example/team/events");
        }

        @Test
        @DisplayName("값이 빈 문자열이면 실패한다")
        void emptyValue() {
            assertParseFails("https://linearsolve.example/team/events?assignment=");
        }

        @Test
        @DisplayName("값이 공백뿐이면 실패한다")
        void blankValue() {
            assertParseFails("https://linearsolve.example/team/events?assignment=%20%20");
        }

        @Test
        @DisplayName("URL 이 아닌 문자열은 실패한다")
        void notAUrl() {
            assertParseFails("그냥 문자열 assignment=" + ASSIGNMENT_ID);
        }

        @Test
        @DisplayName("깨진 퍼센트 인코딩은 실패한다")
        void brokenPercentEncoding() {
            assertParseFails("https://linearsolve.example/team/events?assignment=%zz");
        }

        private void assertParseFails(String url) {
            assertThatThrownBy(() -> AssignmentUrlParser.parse(url))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_BOJ_PRACTICE_URL);
        }
    }
}
