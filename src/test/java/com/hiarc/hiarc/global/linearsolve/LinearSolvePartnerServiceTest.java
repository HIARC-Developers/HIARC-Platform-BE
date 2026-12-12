package com.hiarc.hiarc.global.linearsolve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveUserApi;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerTierDto;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserListResponse;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResult;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveRequestGuard;
import com.hiarc.hiarc.global.properties.LinearSolvePartnerProperties;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link LinearSolvePartnerService} 단위 테스트.
 *
 * <p>HTTP 는 타지 않는다 — {@code @HttpExchange} 인터페이스를 목킹해 <b>제약 검증 · 분할 병합 · 누락 핸들 처리 · 스키마 검증</b>만 본다. 와이어
 * 포맷은 {@code api/*ApiTest} 의 골든 페이로드 테스트가 담당한다.
 */
@ExtendWith(MockitoExtension.class)
class LinearSolvePartnerServiceTest {

    private static final OffsetDateTime FROM = OffsetDateTime.parse("2026-07-26T13:50:00+09:00");
    private static final OffsetDateTime TO = OffsetDateTime.parse("2026-07-26T14:00:00+09:00");

    @Mock
    private LinearSolveUserApi userApi;

    private LinearSolvePartnerService service() {
        return new LinearSolvePartnerService(
                userApi, new LinearSolveRequestGuard(new LinearSolvePartnerProperties(200, Duration.ofDays(1))));
    }

    private static UserSolvedStats stats(int solved) {
        return new UserSolvedStats(solved, List.of());
    }

    private static List<String> handles(int count) {
        return IntStream.range(0, count).mapToObj("user%d"::formatted).toList();
    }

    // --- solved-stats ---------------------------------------------------------

    @Test
    @DisplayName("200명 이하는 한 번만 호출하고 결과를 그대로 돌려준다")
    void fetchesSolvedStatsInOneCall() {
        given(userApi.getSolvedStats(any()))
                .willReturn(new SolvedStatsResponse(FROM, TO, Map.of("gildong", stats(3)), List.of("younghee")));

        SolvedStatsResult result = service().fetchSolvedStats(List.of("gildong", "younghee"), FROM, TO);

        assertThat(result.users()).containsOnlyKeys("gildong");
        assertThat(result.missingHandles()).containsExactly("younghee");
        verify(userApi).getSolvedStats(any());
    }

    @Test
    @DisplayName("200명을 넘으면 나눠 호출하고 users·missing_handles 를 병합한다")
    void mergesChunkedSolvedStats() {
        given(userApi.getSolvedStats(any()))
                .willReturn(
                        new SolvedStatsResponse(FROM, TO, Map.of("user0", stats(1)), List.of("gone0")),
                        new SolvedStatsResponse(FROM, TO, Map.of("user200", stats(2)), List.of("gone1")));

        SolvedStatsResult result = service().fetchSolvedStats(handles(201), FROM, TO);

        ArgumentCaptor<SolvedStatsRequest> captor = ArgumentCaptor.forClass(SolvedStatsRequest.class);
        verify(userApi, org.mockito.Mockito.times(2)).getSolvedStats(captor.capture());
        assertThat(captor.getAllValues()).extracting(r -> r.handles().size()).containsExactly(200, 1);
        assertThat(captor.getAllValues())
                .allSatisfy(request -> assertThat(request.breakdown()).isEqualTo(SolvedStatsRequest.BREAKDOWN_TIER));

        assertThat(result.users()).containsOnlyKeys("user0", "user200");
        assertThat(result.missingHandles()).containsExactly("gone0", "gone1");
    }

    @Test
    @DisplayName("허용 기간을 넘기면 호출조차 하지 않는다 — 왕복은 쿼터만 태운다")
    void rejectsOversizedRangeBeforeCalling() {
        assertThatThrownBy(() -> service().fetchSolvedStats(List.of("gildong"), FROM, FROM.plusDays(2)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_INVALID_RANGE);

        verifyNoInteractions(userApi);
    }

    @Test
    @DisplayName("users 가 없는 응답은 스키마 불일치로 즉시 드러낸다")
    void rejectsSolvedStatsWithoutUsers() {
        given(userApi.getSolvedStats(any())).willReturn(new SolvedStatsResponse(FROM, TO, null, null));

        assertThatThrownBy(() -> service().fetchSolvedStats(List.of("gildong"), FROM, TO))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
    }

    // --- 티어 -----------------------------------------------------------------

    @Test
    @DisplayName("tier.level 이 비면 스키마 불일치다 — 정렬·비교의 유일한 축이라 null 이면 레이팅 반영이 불가능하다")
    void rejectsUserWithoutTierLevel() {
        given(userApi.getUsers(anyString()))
                .willReturn(new PartnerUserListResponse(
                        Map.of(
                                "gildong",
                                new PartnerUserResponse(
                                        "gildong", new PartnerTierDto(null, "Gold III", 1742), 320, TO)),
                        List.of()));

        assertThatThrownBy(() -> service().fetchTiers(List.of("gildong")))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
    }

    @Test
    @DisplayName("다건 티어 조회는 핸들을 쉼표로 이어 붙여 넘긴다")
    void joinsHandlesForBatchTier() {
        given(userApi.getUsers(anyString()))
                .willReturn(new PartnerUserListResponse(
                        Map.of(
                                "gildong",
                                new PartnerUserResponse("gildong", new PartnerTierDto(13, "Gold III", 1742), 320, TO)),
                        List.of()));

        service().fetchTiers(List.of("gildong", "chulsoo"));

        verify(userApi).getUsers("gildong,chulsoo");
    }

    @Test
    @DisplayName("다건 티어 조회의 미확인 핸들은 실패가 아니다 — 아는 사용자만 돌려준다")
    void surfacesMissingHandlesInBatchTier() {
        PartnerUserResponse known =
                new PartnerUserResponse("gildong", new PartnerTierDto(13, "Gold III", 1742), 320, TO);
        given(userApi.getUsers(anyString()))
                .willReturn(new PartnerUserListResponse(Map.of("gildong", known), List.of("chulsoo")));

        assertThat(service().fetchTiers(List.of("gildong", "chulsoo"))).containsExactly(known);
    }

    @Test
    @DisplayName("users 가 없는 다건 티어 응답은 스키마 불일치로 즉시 드러낸다")
    void rejectsBatchTierWithoutUsers() {
        given(userApi.getUsers(anyString())).willReturn(new PartnerUserListResponse(null, List.of()));

        assertThatThrownBy(() -> service().fetchTiers(List.of("gildong")))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
    }
}
