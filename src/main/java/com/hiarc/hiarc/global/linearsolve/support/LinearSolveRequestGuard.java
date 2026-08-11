package com.hiarc.hiarc.global.linearsolve.support;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.LinearSolvePartnerProperties;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * {@code POST /users/solved-stats} 의 호출 제약을 <b>호출 전에</b> 검증한다. 명세서 §4.2.
 *
 * <p>서버도 같은 검증을 하지만, 넘겨 보내고 {@code 422} 를 받는 왕복은 레이트 리밋만 태운다. 게다가 스케줄러에서 조용히 실패하면 원인을 찾기 어렵다.
 *
 * <p>순수 함수라 스프링 없이 단위 테스트할 수 있다.
 */
@Component
@RequiredArgsConstructor
public class LinearSolveRequestGuard {

    private final LinearSolvePartnerProperties properties;

    /**
     * 조회 기간을 검증한다. {@code [from, to)} <b>반개구간</b>이며 최대 길이는 {@code max-lookback}(기본 1일)이다.
     *
     * <p>정확히 최대 길이인 구간은 통과시킨다 — "최대 1일"은 1일을 포함한다.
     *
     * @throws GeneralException 순서가 뒤집혔거나 허용 길이를 넘겼을 때
     */
    public void validateRange(OffsetDateTime from, OffsetDateTime to) {
        if (from == null || to == null || !from.isBefore(to)) {
            throw new GeneralException(ErrorStatus.LINEARSOLVE_INVALID_RANGE);
        }
        if (Duration.between(from, to).compareTo(properties.maxLookback()) > 0) {
            throw new GeneralException(ErrorStatus.LINEARSOLVE_INVALID_RANGE);
        }
    }

    /**
     * 핸들 목록을 호출당 최대 개수({@code max-handles-per-request}, 기본 200)로 쪼갠다.
     *
     * <p>150명을 한 번에 조회하는 것이 이 API 의 목적이므로 보통은 청크가 1개다. 학회 규모가 200명을 넘으면 자동으로 나뉜다.
     *
     * @throws GeneralException 목록이 비었을 때 — 빈 호출은 쿼터만 쓰고 얻는 게 없다.
     */
    public List<List<String>> chunkHandles(List<String> handles) {
        if (handles == null || handles.isEmpty()) {
            throw new GeneralException(ErrorStatus.LINEARSOLVE_TOO_MANY_HANDLES);
        }
        int chunkSize = properties.maxHandlesPerRequest();
        List<List<String>> chunks = new ArrayList<>();
        for (int start = 0; start < handles.size(); start += chunkSize) {
            chunks.add(List.copyOf(handles.subList(start, Math.min(start + chunkSize, handles.size()))));
        }
        return chunks;
    }

    /**
     * 단일 호출에 담을 수 있는 크기인지 검증한다. 배치 티어 조회({@code GET /users?handles=}) 처럼 분할 병합 로직이 없는 경로에서 쓴다.
     *
     * @throws GeneralException 비었거나 최대 개수를 넘겼을 때
     */
    public void validateHandleCount(List<String> handles) {
        if (handles == null || handles.isEmpty() || handles.size() > properties.maxHandlesPerRequest()) {
            throw new GeneralException(ErrorStatus.LINEARSOLVE_TOO_MANY_HANDLES);
        }
    }
}
