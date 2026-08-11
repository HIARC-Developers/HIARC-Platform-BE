package com.hiarc.hiarc.global.properties;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * LinearSolve 파트너 API 의 호출 제약. 명세서 §4.2.
 *
 * <p>서버가 강제하는 값이지만 클라이언트에서 먼저 검증한다 — 200명·1일을 넘겨 보내면 어차피 {@code 422} 로 되돌아오고, 그 왕복은 레이트 리밋만 태운다.
 *
 * <p>명세가 아직 초안(v0.4)이라 값이 바뀔 수 있어 상수가 아니라 프로퍼티로 둔다.
 *
 * <p>base URL·타임아웃은 여기가 아니라 {@code spring.http.serviceclient.linearsolve-partner.*} 가 담당한다(Boot 의
 * HTTP Service Client 프로퍼티). 자격증명은 {@code spring.security.oauth2.client.registration.linearsolve-partner}
 * 다.
 *
 * @param maxHandlesPerRequest {@code POST /users/solved-stats} 의 호출당 최대 핸들 수
 * @param maxLookback {@code [from, to)} 반개구간의 최대 길이
 */
@ConfigurationProperties(prefix = "linearsolve.partner")
public record LinearSolvePartnerProperties(int maxHandlesPerRequest, Duration maxLookback) {}
