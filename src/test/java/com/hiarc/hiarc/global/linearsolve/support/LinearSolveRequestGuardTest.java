package com.hiarc.hiarc.global.linearsolve.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.LinearSolvePartnerProperties;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.IntStream;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link LinearSolveRequestGuard} 단위 테스트. 명세서 §4.2 의 제약(200명 · 1일 · 반개구간)을 고정한다. */
class LinearSolveRequestGuardTest {

    private static final OffsetDateTime FROM = OffsetDateTime.parse("2026-07-26T00:00:00+09:00");

    private final LinearSolveRequestGuard guard =
            new LinearSolveRequestGuard(new LinearSolvePartnerProperties(200, Duration.ofDays(1)));

    private static List<String> handles(int count) {
        return IntStream.range(0, count).mapToObj("user%d"::formatted).toList();
    }

    @Test
    @DisplayName("정확히 1일인 구간은 통과한다 — '최대 1일'은 1일을 포함한다")
    void allowsExactlyOneDay() {
        assertThatCode(() -> guard.validateRange(FROM, FROM.plusDays(1))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("1일을 1초라도 넘기면 거부한다")
    void rejectsOverOneDay() {
        assertThatThrownBy(() -> guard.validateRange(FROM, FROM.plusDays(1).plusSeconds(1)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_INVALID_RANGE);
    }

    @Test
    @DisplayName("from == to 인 빈 구간은 거부한다 — [from, to) 반개구간이라 아무것도 담기지 않는다")
    void rejectsEmptyRange() {
        assertThatThrownBy(() -> guard.validateRange(FROM, FROM))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_INVALID_RANGE);
    }

    @Test
    @DisplayName("순서가 뒤집힌 구간은 거부한다")
    void rejectsReversedRange() {
        assertThatThrownBy(() -> guard.validateRange(FROM.plusHours(1), FROM)).isInstanceOf(GeneralException.class);
    }

    @Test
    @DisplayName("null 경계는 거부한다")
    void rejectsNullBounds() {
        assertThatThrownBy(() -> guard.validateRange(null, FROM)).isInstanceOf(GeneralException.class);
        assertThatThrownBy(() -> guard.validateRange(FROM, null)).isInstanceOf(GeneralException.class);
    }

    @Test
    @DisplayName("200명 이하면 청크가 1개다 — 학회 규모(약 150명)의 정상 경로")
    void keepsSingleChunkUnderLimit() {
        assertThat(guard.chunkHandles(handles(150)))
                .singleElement(InstanceOfAssertFactories.list(String.class))
                .hasSize(150);
    }

    @Test
    @DisplayName("정확히 200명도 한 번에 보낸다")
    void keepsSingleChunkAtLimit() {
        assertThat(guard.chunkHandles(handles(200)))
                .singleElement(InstanceOfAssertFactories.list(String.class))
                .hasSize(200);
    }

    @Test
    @DisplayName("201명이면 200 + 1 로 나눈다")
    void splitsOverLimit() {
        List<List<String>> chunks = guard.chunkHandles(handles(201));

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(0)).hasSize(200).first().isEqualTo("user0");
        assertThat(chunks.get(1)).containsExactly("user200");
    }

    @Test
    @DisplayName("나눠도 원래 순서와 전체 명단이 보존된다")
    void preservesOrderAcrossChunks() {
        List<String> original = handles(450);

        assertThat(guard.chunkHandles(original).stream().flatMap(List::stream).toList())
                .isEqualTo(original);
    }

    @Test
    @DisplayName("빈 명단은 거부한다 — 쿼터만 쓰고 얻는 게 없다")
    void rejectsEmptyHandles() {
        assertThatThrownBy(() -> guard.chunkHandles(List.of()))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_TOO_MANY_HANDLES);
        assertThatThrownBy(() -> guard.chunkHandles(null)).isInstanceOf(GeneralException.class);
    }

    @Test
    @DisplayName("분할하지 않는 경로는 200명을 넘기면 바로 거부한다")
    void rejectsOversizedBatchWithoutChunking() {
        assertThatCode(() -> guard.validateHandleCount(handles(200))).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.validateHandleCount(handles(201)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_TOO_MANY_HANDLES);
        assertThatThrownBy(() -> guard.validateHandleCount(List.of())).isInstanceOf(GeneralException.class);
    }
}
