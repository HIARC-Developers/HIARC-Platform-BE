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
 * solved.ac API v4 — 사용자 확인·프로필·활동 피드.
 *
 * <p>호스트는 애너테이션이 아니라 {@code spring.http.serviceclient.solvedac.base-url} 이 담당한다. 여기에는 {@code /api/v4}
 * 아래 경로만 적는다.
 *
 * <p>도메인 코드는 이 인터페이스를 직접 주입받지 말고 {@link com.hiarc.hiarc.global.solvedac.SolvedAcFacade} 를 쓴다. 요청 예산 대기와
 * 응답 검증이 거기에 있다.
 */
@HttpExchange("/api/v4")
public interface SolvedAcUserApi {

    /**
     * 액세스 토큰이 대표하는 사용자. scope {@code profile}.
     *
     * <p>사용자 토큰은 호출마다 인자로 받는다. 빈이나 필드에 담지 않는다.
     *
     * @param authorization {@code Bearer <access_token>}
     */
    @GetExchange("/me")
    SolvedAcMeResponse getMe(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);

    /** 핸들의 공개 프로필. 사용자가 없으면 {@code 404}. */
    @GetExchange("/users/{handle}")
    SolvedAcUserResponse getUser(@PathVariable("handle") String handle);

    /**
     * 시간 역순 활동 피드 한 페이지.
     *
     * @param before 이전 페이지의 {@code nextCursor}. 첫 페이지면 {@code null} 이고, 그러면 쿼리에서 빠진다
     * @param limit 1~500
     */
    @GetExchange("/users/{handle}/activity/feed")
    SolvedAcActivityFeedResponse getActivityFeed(
            @PathVariable("handle") String handle,
            @RequestParam(name = "before", required = false) String before,
            @RequestParam("limit") int limit);
}
