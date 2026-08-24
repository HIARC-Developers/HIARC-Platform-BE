package com.hiarc.hiarc.global.linearsolve.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link LinearSolveHandles} 단위 테스트. */
class LinearSolveHandlesTest {

    @Test
    @DisplayName("접두사 상수가 V14 마이그레이션의 리터럴과 같다")
    void prefixMatchesMigrationLiteral() {
        // V14__prefix_legacy_google_member_values.sql 이 '[GOOGLE]' 를 붙인다.
        // 한쪽만 바뀌면 걸러지지 않고 파트너 API 로 새어 나간다.
        assertThat(LinearSolveHandles.LEGACY_GOOGLE_PREFIX).isEqualTo("[GOOGLE]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"[GOOGLE]gildong", "[google]gildong", "[Google]chulsoo"})
    @DisplayName("대소문자를 무시하고 접두사를 알아본다 — 배치가 핸들을 소문자로 정규화한다")
    void detectsPrefixIgnoringCase(String handle) {
        assertThat(LinearSolveHandles.isLegacyGooglePrefixed(handle)).isTrue();
        assertThat(LinearSolveHandles.isSyncable(handle)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"gildong", "chulsoo", "google_fan", "gOOGLE"})
    @DisplayName("접두사가 없는 정상 핸들은 통과시킨다")
    void allowsNormalHandles(String handle) {
        assertThat(LinearSolveHandles.isLegacyGooglePrefixed(handle)).isFalse();
        assertThat(LinearSolveHandles.isSyncable(handle)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("비어 있는 핸들은 접두사도 아니고 전송 대상도 아니다")
    void blankIsNeitherPrefixedNorSyncable(String handle) {
        assertThat(LinearSolveHandles.isLegacyGooglePrefixed(handle)).isFalse();
        assertThat(LinearSolveHandles.isSyncable(handle)).isFalse();
    }
}
