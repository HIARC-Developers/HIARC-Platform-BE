package com.hiarc.hiarc.global.linearsolve;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveUserApi;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserListResponse;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResult;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveRequestGuard;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

/**
 * LinearSolve 파트너 API 의 도메인 진입점. 명세서 §4.
 *
 * <p>도메인 코드는 {@code api/} 의 {@code @HttpExchange} 인터페이스를 직접 주입받지 말고 이 클래스를 쓴다. 명세서 §8 체크리스트 중 <b>클라이언트가
 * 책임지는 항목</b>이 여기 모여 있기 때문이다:
 *
 * <ul>
 *   <li>200명·1일 제약을 호출 <b>전에</b> 검증하고, 초과 명단은 자동으로 나눠 호출한다
 *   <li>{@code missing_handles} 를 삼키지 않고 반환값에 실어 올리면서 동시에 경고 로그를 남긴다
 *   <li>필수 필드가 비면 {@code LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH} 로 즉시 드러낸다 — 명세가 초안(v0.4)이라
 *       필드명·형태가 바뀔 수 있고, 조용히 null 로 흘러 들어가면 집계가 틀어진 뒤에야 발견된다
 * </ul>
 *
 * <p>통합 테스트는 이 클래스를 {@code @MockitoBean} 으로 대체해 실제 호출을 차단한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LinearSolvePartnerService {

    private final LinearSolveUserApi userApi;
    private final LinearSolveRequestGuard requestGuard;

    // --- 사용자 (§4.1 · §4.2) -------------------------------------------------

    /**
     * 다건 티어 조회. 명세서 §4.1.
     *
     * <p>분할 병합을 하지 않는다 — 티어는 {@code solved-stats} 와 달리 배치 크기를 넘길 일이 드물고, 조용히 여러 번 호출하는 것보다 명단이 너무 크다는
     * 사실을 드러내는 편이 낫다.
     *
     * <p>응답 봉투는 {@code solved-stats} 와 같다(2026-08-26 실측, 이슈 #189). 미확인 핸들은 요청 실패가 아니라
     * {@code missing_handles} 로 내려오므로 예외로 만들지 않고 경고로 드러낸다 — §3.4 의 스킵 정책과 같은 태도다.
     */
    public List<PartnerUserResponse> fetchTiers(List<String> handles) {
        requestGuard.validateHandleCount(handles);
        PartnerUserListResponse response = userApi.getUsers(String.join(",", handles));
        if (response == null || response.users() == null) {
            throw schemaMismatch("GET /users/ 응답에 users 가 없다");
        }
        if (!CollectionUtils.isEmpty(response.missingHandles())) {
            log.warn(
                    "LinearSolve 티어 조회 미확인 핸들 {}건: {}",
                    response.missingHandles().size(),
                    response.missingHandles());
        }
        return response.users().values().stream().map(this::validateUser).toList();
    }

    /**
     * 기간별 푼 문제 배치 조회. 명세서 §4.2 — 이 클라이언트의 핵심 경로다.
     *
     * <p>{@code [from, to)} 반개구간이며 최대 1일이다. 핸들이 200명을 넘으면 자동으로 나눠 호출하고 결과를 합친다.
     *
     * <p>티어는 풀이 시작 시점 값이 고정되어 있어 같은 구간을 다시 조회해도 값이 같다 — <b>백필이 안전하고 스냅샷을 따로 보관할 필요가 없다.</b>
     */
    public SolvedStatsResult fetchSolvedStats(List<String> handles, OffsetDateTime from, OffsetDateTime to) {
        requestGuard.validateRange(from, to);
        List<List<String>> chunks = requestGuard.chunkHandles(handles);

        Map<String, UserSolvedStats> mergedUsers = new LinkedHashMap<>();
        List<String> mergedMissing = new ArrayList<>();

        for (List<String> chunk : chunks) {
            SolvedStatsResponse response =
                    userApi.getSolvedStats(SolvedStatsRequest.withTierBreakdown(chunk, from, to));
            if (response == null || response.users() == null) {
                throw schemaMismatch("POST /users/solved-stats/ 응답에 users 가 없다");
            }
            mergedUsers.putAll(response.users());
            if (!CollectionUtils.isEmpty(response.missingHandles())) {
                mergedMissing.addAll(response.missingHandles());
            }
        }

        if (!mergedMissing.isEmpty()) {
            // 전체를 실패시키지 않는 것이 명세의 의도지만, 명단이 어긋났다는 신호는 남겨야 한다.
            log.warn("LinearSolve solved-stats 미확인 핸들 {}건: {}", mergedMissing.size(), mergedMissing);
        }
        return new SolvedStatsResult(Map.copyOf(mergedUsers), List.copyOf(mergedMissing));
    }

    // --- 공통 -----------------------------------------------------------------

    private PartnerUserResponse validateUser(PartnerUserResponse user) {
        // level 은 정렬·비교의 유일한 축이다(label 은 표시용). 비면 레이팅 반영이 불가능하다.
        if (user == null
                || user.handle() == null
                || user.tier() == null
                || user.tier().level() == null) {
            throw schemaMismatch("사용자 응답에 handle 또는 tier.level 이 없다");
        }
        return user;
    }

    /** 명세와 어긋난 응답. 즉시 드러내고 LinearSolve 와 협의해야 한다(명세서 §8). */
    private GeneralException schemaMismatch(String detail) {
        log.error("LinearSolve 응답 스키마 불일치: {}", detail);
        return new GeneralException(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
    }
}
