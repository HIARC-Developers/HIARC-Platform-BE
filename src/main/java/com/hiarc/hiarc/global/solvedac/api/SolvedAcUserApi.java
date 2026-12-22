package com.hiarc.hiarc.global.solvedac.api;

import com.hiarc.hiarc.global.solvedac.dto.SolvedAcActivityFeedResponse;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcMeResponse;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcUserResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * 직접 주입 금지. 도메인 코드는 요청 예산 대기와 응답 검증이 있는 {@link com.hiarc.hiarc.global.solvedac.SolvedAcFacade} 사용.
 * 호스트는 {@code spring.http.serviceclient.solvedac.base-url} 이 담당하므로 {@code /api/v4} 아래 경로만 작성
 */
@HttpExchange("/api/v4")
public interface SolvedAcUserApi {

    /**
     * scope {@code profile}. 사용자 토큰은 호출마다 인자로 받고 빈이나 필드에 보관 금지
     *
     * @param authorization {@code Bearer <access_token>}
     */
    @GetExchange("/me")
    SolvedAcMeResponse getMe(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);

    /** 사용자가 없으면 {@code 404} */
    @GetExchange("/users/{handle}")
    SolvedAcUserResponse getUser(@PathVariable("handle") String handle);

    /**
     * @param before 이전 페이지의 {@code nextCursor}. 첫 페이지면 {@code null} 이고 쿼리에서 제외
     * @param limit 1~500
     */
    @GetExchange("/users/{handle}/activity/feed")
    SolvedAcActivityFeedResponse getActivityFeed(
            @PathVariable("handle") String handle,
            @RequestParam(name = "before", required = false) String before,
            @RequestParam("limit") int limit);
}
