package com.hiarc.hiarc.global.linearsolve.api;

import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserListResponse;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * LinearSolve 파트너 API — 사용자 티어·풀이 통계. 명세서 §4.1 · §4.2. 스코프 {@code partner.users.read}.
 *
 * <p>base URL 은 애너테이션이 아니라 {@code spring.http.serviceclient.linearsolve-partner.base-url} 이 담당한다
 * ({@code LinearSolveClientConfig} 의 그룹 설정). 여기에 절대 경로를 적지 말 것.
 *
 * <p><b>모든 경로는 {@code /} 로 끝나야 한다</b>(명세서 v0.5.2 §02). 슬래시를 빼면 Django 가 {@code 301} 로 되돌리는데,
 * {@code GET} 은 리다이렉트를 따라가 성공하는 것처럼 보이지만 {@code POST}·{@code PUT} 은 본문이 유실되어 라우팅 미스로
 * 떨어진다 — 실제로 2026-08-23 에 {@code POST /studies} 가 Django 기본 <b>HTML</b> 404 를 받아 스터디 프로비저닝이
 * 조용히 실패했다. 이 규칙은 이 패키지의 네 인터페이스 전부에 적용된다.
 *
 * <p>도메인 코드는 이 인터페이스를 직접 주입받지 말고 {@link
 * com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService} 를 쓴다 — 200명·1일 제약 검증과 {@code missing_handles}
 * 처리가 거기에 있다.
 */
public interface LinearSolveUserApi {

    /** 단건 티어 조회. 명세서 §4.1. */
    @GetExchange("/users/{handle}/")
    PartnerUserResponse getUser(@PathVariable String handle);

    /**
     * 다건 티어 조회. 명세서 §4.1 — {@code ?handles=a,b,c}.
     *
     * <p>쉼표는 전송 시 {@code %2C} 로 인코딩되지만 서버가 퍼센트 디코딩하면 같은 값이다. {@code List<String>} 으로 받으면
     * {@code handles=a&handles=b} 로 나가 명세와 달라지므로 문자열 하나로 받는다.
     *
     * @param handles 쉼표로 이어 붙인 핸들 목록
     */
    @GetExchange("/users/")
    PartnerUserListResponse getUsers(@RequestParam("handles") String handles);

    /**
     * 기간별 푼 문제 배치 조회. 명세서 §4.2 — 순차 폴링을 대체하는 핵심 엔드포인트다.
     *
     * <p>읽기 전용이지만 핸들 목록이 길어 {@code POST} 본문으로 받는다.
     */
    @PostExchange("/users/solved-stats/")
    SolvedStatsResponse getSolvedStats(@RequestBody SolvedStatsRequest request);
}
