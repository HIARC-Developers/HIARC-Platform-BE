package com.hiarc.hiarc.domain.auth.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@link HongikEmailPolicy} 단위 테스트.
 *
 * <p>이 정책이 학회 소속 검증을 대신하므로, 통과 조건을 넓히는 회귀가 생기지 않도록 거부 케이스를 특히 촘촘히 고정한다.
 */
class HongikEmailPolicyTest {

    private final HongikEmailPolicy policy = new HongikEmailPolicy(new EmailVerificationProperties(
            300L, 60L, 5, 10, "no-reply@hiarc.test", List.of("mail.hongik.ac.kr", "g.hongik.ac.kr")));

    @Nested
    @DisplayName("normalize()")
    class Normalize {

        @Test
        @DisplayName("앞뒤 공백을 제거하고 소문자로 바꾼다")
        void trimsAndLowercases() {
            assertThat(policy.normalize("  Hong@Mail.Hongik.AC.KR ")).isEqualTo("hong@mail.hongik.ac.kr");
        }

        @Test
        @DisplayName("null 은 그대로 null")
        void nullStaysNull() {
            assertThat(policy.normalize(null)).isNull();
        }
    }

    @Nested
    @DisplayName("isAllowed() — 통과")
    class Allowed {

        @ParameterizedTest
        @ValueSource(strings = {"hong@mail.hongik.ac.kr", "hong@g.hongik.ac.kr"})
        @DisplayName("허용 도메인 두 개는 통과한다")
        void allowsBothDomains(String email) {
            assertThat(policy.isAllowed(email)).isTrue();
        }

        @Test
        @DisplayName("대문자·공백이 섞여도 정규화 후 통과한다")
        void allowsUppercase() {
            assertThat(policy.isAllowed(" HONG@MAIL.HONGIK.AC.KR ")).isTrue();
        }
    }

    @Nested
    @DisplayName("isAllowed() — 거부")
    class Rejected {

        @Test
        @DisplayName("hongik.ac.kr 루트 도메인은 거부한다")
        void rejectsRootDomain() {
            assertThat(policy.isAllowed("hong@hongik.ac.kr")).isFalse();
        }

        @Test
        @DisplayName("서브도메인(x.mail.hongik.ac.kr)은 거부한다")
        void rejectsSubdomain() {
            assertThat(policy.isAllowed("hong@x.mail.hongik.ac.kr")).isFalse();
        }

        @Test
        @DisplayName("허용 도메인을 접두사로 갖는 외부 도메인은 거부한다")
        void rejectsPrefixLookalike() {
            assertThat(policy.isAllowed("hong@mail.hongik.ac.kr.evil.com")).isFalse();
        }

        @Test
        @DisplayName("'@' 가 없으면 거부한다")
        void rejectsMissingAt() {
            assertThat(policy.isAllowed("hong.mail.hongik.ac.kr")).isFalse();
        }

        @Test
        @DisplayName("'@' 가 둘 이상이면 거부한다")
        void rejectsMultipleAt() {
            assertThat(policy.isAllowed("hong@evil.com@mail.hongik.ac.kr")).isFalse();
        }

        @Test
        @DisplayName("로컬 파트가 비어 있으면 거부한다")
        void rejectsEmptyLocalPart() {
            assertThat(policy.isAllowed("@mail.hongik.ac.kr")).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        @DisplayName("빈 문자열·공백은 거부한다")
        void rejectsBlank(String email) {
            assertThat(policy.isAllowed(email)).isFalse();
        }

        @Test
        @DisplayName("null 은 거부한다")
        void rejectsNull() {
            assertThat(policy.isAllowed(null)).isFalse();
        }
    }

    @Test
    @DisplayName("허용 목록이 비어 있으면 아무것도 통과하지 못한다 (fail closed)")
    void emptyAllowListRejectsEverything() {
        HongikEmailPolicy emptyPolicy =
                new HongikEmailPolicy(new EmailVerificationProperties(300L, 60L, 5, 10, "no-reply@hiarc.test", null));

        assertThat(emptyPolicy.isAllowed("hong@mail.hongik.ac.kr")).isFalse();
    }
}
