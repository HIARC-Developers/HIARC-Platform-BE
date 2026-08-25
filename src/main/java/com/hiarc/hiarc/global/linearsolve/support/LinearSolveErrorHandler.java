package com.hiarc.hiarc.global.linearsolve.support;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerErrorResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * LinearSolve 파트너 API 의 오류 응답을 {@link GeneralException} 으로 변환한다. 명세서 §3.
 *
 * <p>응답 형식은 {@code {"error": {"code": "…", "message": "…", "detail": {…}}}} 이다. <b>봉투의 {@code code} 를 1순위로
 * 매핑하고 상태 코드는 폴백으로만 쓴다.</b> 같은 상태 코드에 서로 다른 {@code code} 가 오기 때문이다 — 명세서 §02 표는 422 를
 * {@code invalid_range} 하나로 적었지만 v0.5.2 §3.6 이 {@code 422 invalid_request} 를 공식화했다. 상태 코드만 보면
 * 기간 파라미터가 없는 {@code GET /users/} 실패에도 "조회 기간이 허용 범위를 벗어났습니다" 가 찍혀 원인을 가린다.
 *
 * <p><b>4xx 인데 본문이 봉투가 아니면 요청이 API 에 닿지도 못한 것이다.</b> 명세서 v0.5.2 §03 이 미제공 엔드포인트조차 JSON
 * 404 봉투를 준다고 못박았으므로, 봉투가 아닌 4xx(예: Django 기본 HTML 404)는 라우팅·프록시 문제로 보고
 * {@link ErrorStatus#LINEARSOLVE_ENDPOINT_UNAVAILABLE} 로 넘긴다 — 설정 문제라 재시도가 해결하지 않는다. 이때
 * {@code Content-Type} · {@code Server} 헤더를 함께 남겨 어느 계층에서 끊겼는지 판별할 수 있게 한다.
 *
 * <p>다만 <b>5xx 와 빈 본문은 종전대로 상태 코드로 매핑한다.</b> 봉투가 없는 5xx 는 게이트웨이 일시 장애일 수 있어 재시도가 옳고,
 * 빈 본문(예: {@code WWW-Authenticate} 만 붙은 401)은 봉투와 모순되는 증거가 아니다 — 여기서 재시도 불가로 돌리면 토큰
 * 재발급 경로가 끊긴다.
 *
 * <p>상태 코드 매핑은 우리 API 소비자 관점이다. LinearSolve 가 401/403 을 주는 것은 <b>우리 서버의 자격증명 문제</b>이지 호출한 사용자의 잘못이 아니므로
 * 502 로 노출한다. 404 만 그대로 404 로 흘린다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LinearSolveErrorHandler implements RestClient.ResponseSpec.ErrorHandler {

    /** 명세서 §3 — 남은 쿼터 헤더. 이 값 이하로 떨어지면 경고를 남긴다. */
    public static final String RATE_LIMIT_REMAINING_HEADER = "X-RateLimit-Remaining";

    private static final String RETRY_AFTER_HEADER = "Retry-After";
    private static final String CONTENT_TYPE_HEADER = "Content-Type";
    private static final String SERVER_HEADER = "Server";
    private static final int MAX_LOGGED_BODY_LENGTH = 1000;

    private final JsonMapper jsonMapper;

    @Override
    public void handle(HttpRequest request, ClientHttpResponse response) throws IOException {
        String body = readBody(response);
        int status = response.getStatusCode().value();
        // 봉투를 한 번만 파싱해 로그와 매핑이 같은 값을 보게 한다. 파싱에 실패하면 null 이다.
        PartnerErrorResponse envelope = parseEnvelope(body);
        String summary = describe(envelope, body);

        // 429 는 재시도 판단에 Retry-After 가 필요하므로 따로 로그를 남긴다.
        // 자동 재시도는 하지 않는다 — 호출자가 스케줄러라 다음 주기에 자연히 다시 시도된다.
        if (status == HttpStatus.TOO_MANY_REQUESTS.value()) {
            log.warn(
                    "LinearSolve 레이트 리밋: [{}] {} retryAfter={} body={}",
                    request.getMethod(),
                    request.getURI(),
                    response.getHeaders().getFirst(RETRY_AFTER_HEADER),
                    summary);
            throw new GeneralException(ErrorStatus.LINEARSOLVE_RATE_LIMITED);
        }

        // 4xx 인데 봉투가 아니면 요청이 API 에 닿지도 못했다는 뜻이다 — 어느 계층에서 끊겼는지 알아야 고칠 수 있다.
        if (envelope == null && !body.isBlank() && response.getStatusCode().is4xxClientError()) {
            log.error(
                    "LinearSolve 응답이 파트너 오류 봉투가 아니다(라우팅·프록시 확인 필요): [{}] {} status={} contentType={} server={} body={}",
                    request.getMethod(),
                    request.getURI(),
                    response.getStatusCode(),
                    response.getHeaders().getFirst(CONTENT_TYPE_HEADER),
                    response.getHeaders().getFirst(SERVER_HEADER),
                    summary);
            throw new GeneralException(ErrorStatus.LINEARSOLVE_ENDPOINT_UNAVAILABLE);
        }

        log.warn(
                "LinearSolve 파트너 API 오류: [{}] {} status={} body={}",
                request.getMethod(),
                request.getURI(),
                response.getStatusCode(),
                summary);

        throw new GeneralException(toErrorStatus(status, envelope == null ? null : envelope.errorCode()));
    }

    /**
     * 오류 봉투를 우리 에러 코드로 옮긴다. 명세서 §02 · v0.5.2 §3.4 · §3.6.
     *
     * <p><b>{@code code} 가 1순위다.</b> 같은 상태 코드에 서로 다른 {@code code} 가 오기 때문이다(422 =
     * {@code invalid_range} 또는 {@code invalid_request}). 명세에 없는 {@code code} 는 상태 코드로 폴백한다 — 명세가 아직
     * 초안이라 새 값이 늘어날 수 있고, 그때 조용히 틀린 의미를 붙이는 것보다 일반 오류로 두는 편이 낫다.
     *
     * <p>상태 코드 폴백은 {@link HttpStatus} 상수가 아니라 <b>정수 값</b>으로 분기한다. Spring 7 의 {@code HttpStatus} 에는
     * 같은 코드를 가리키는 별칭 상수가 있어({@code UNPROCESSABLE_CONTENT} · {@code UNPROCESSABLE_ENTITY} 둘 다 422)
     * {@code HttpStatus.resolve(422)} 가 어느 쪽을 돌려줄지에 매핑이 좌우된다 — enum switch 로 두면 422 가 조용히
     * 일반 오류로 흘러간다.
     */
    private static ErrorStatus toErrorStatus(int status, String code) {
        ErrorStatus byCode = fromCode(code);
        return byCode != null ? byCode : fromStatus(status);
    }

    /** 명세가 정의한 {@code code} 값. 모르는 값이면 {@code null} 을 돌려 상태 코드 폴백에 맡긴다. */
    private static ErrorStatus fromCode(String code) {
        if (code == null) {
            return null;
        }
        return switch (code) {
            case "invalid_token" -> ErrorStatus.LINEARSOLVE_UNAUTHORIZED;
            case "insufficient_scope" -> ErrorStatus.LINEARSOLVE_FORBIDDEN;
            case "not_found" -> ErrorStatus.LINEARSOLVE_NOT_FOUND;
            case "invalid_range" -> ErrorStatus.LINEARSOLVE_INVALID_RANGE;
            case "invalid_request" -> ErrorStatus.LINEARSOLVE_INVALID_REQUEST;
            case "rate_limited" -> ErrorStatus.LINEARSOLVE_RATE_LIMITED;
            // v0.5.2 §3.4 · §3.6 의 409 계열. 상태가 바뀌기 전에는 재시도해도 같은 답이다.
            case "group_title_conflict",
                    "not_partner_managed",
                    "already_in_another_team",
                    "ambiguous_handle",
                    "seat_limit_exceeded",
                    "cannot_remove_owner" -> ErrorStatus.LINEARSOLVE_CONFLICT;
            default -> null;
        };
    }

    private static ErrorStatus fromStatus(int status) {
        return switch (status) {
            case 401 -> ErrorStatus.LINEARSOLVE_UNAUTHORIZED;
            case 403 -> ErrorStatus.LINEARSOLVE_FORBIDDEN;
            case 404 -> ErrorStatus.LINEARSOLVE_NOT_FOUND;
            case 409 -> ErrorStatus.LINEARSOLVE_CONFLICT;
            case 422 -> ErrorStatus.LINEARSOLVE_INVALID_RANGE;
            default -> ErrorStatus.LINEARSOLVE_API_ERROR;
        };
    }

    /** 파트너 오류 봉투로 읽는다. 형식이 다르거나 {@code error} 가 비면 {@code null}. */
    private PartnerErrorResponse parseEnvelope(String body) {
        if (body.isBlank()) {
            return null;
        }
        try {
            PartnerErrorResponse parsed = jsonMapper.readValue(body, PartnerErrorResponse.class);
            return parsed == null || parsed.error() == null ? null : parsed;
        } catch (JacksonException e) {
            // 명세와 다른 형식 — 예외로 만들지 않는다. 원문을 남기는 게 협의에 더 쓸모 있다.
            return null;
        }
    }

    /** 봉투면 {@code code: message} 로, 아니면 잘라 낸 원문으로 요약한다. */
    private static String describe(PartnerErrorResponse envelope, String body) {
        if (envelope != null) {
            return envelope.describe();
        }
        return body.isBlank() ? "(empty)" : truncate(body);
    }

    private static String readBody(ClientHttpResponse response) {
        try {
            return StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static String truncate(String body) {
        return body.length() <= MAX_LOGGED_BODY_LENGTH
                ? body
                : body.substring(0, MAX_LOGGED_BODY_LENGTH) + "…(truncated)";
    }
}
