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
 * <p>응답 형식은 {@code {"error": {"code": "…", "message": "…", "detail": {…}}}} 이지만, 명세가 아직 초안(v0.4)이라 형식이
 * 달라질 수 있다. 그래서 <b>파싱 실패를 예외로 만들지 않고</b> 원문 바디를 로그에 남긴 뒤 상태 코드만으로 매핑한다 — 형식이 바뀌어도 호출은 의미 있는 에러로 끝난다.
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
    private static final int MAX_LOGGED_BODY_LENGTH = 1000;

    private final JsonMapper jsonMapper;

    @Override
    public void handle(HttpRequest request, ClientHttpResponse response) throws IOException {
        String body = readBody(response);
        int status = response.getStatusCode().value();
        String summary = describe(body);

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

        log.warn(
                "LinearSolve 파트너 API 오류: [{}] {} status={} body={}",
                request.getMethod(),
                request.getURI(),
                response.getStatusCode(),
                summary);

        throw new GeneralException(toErrorStatus(status));
    }

    /**
     * 명세서 §3 의 상태 코드를 우리 에러 코드로 옮긴다.
     *
     * <p>{@link HttpStatus} 상수가 아니라 <b>정수 값</b>으로 분기한다. Spring 7 의 {@code HttpStatus} 에는 같은 코드를 가리키는
     * 별칭 상수가 있어({@code UNPROCESSABLE_CONTENT} · {@code UNPROCESSABLE_ENTITY} 둘 다 422)
     * {@code HttpStatus.resolve(422)} 가 어느 쪽을 돌려줄지에 매핑이 좌우된다 — enum switch 로 두면 422 가 조용히
     * 일반 오류로 흘러간다.
     */
    private static ErrorStatus toErrorStatus(int status) {
        return switch (status) {
            case 401 -> ErrorStatus.LINEARSOLVE_UNAUTHORIZED;
            case 403 -> ErrorStatus.LINEARSOLVE_FORBIDDEN;
            case 404 -> ErrorStatus.LINEARSOLVE_NOT_FOUND;
            case 422 -> ErrorStatus.LINEARSOLVE_INVALID_RANGE;
            default -> ErrorStatus.LINEARSOLVE_API_ERROR;
        };
    }

    /** 명세서 형식이면 {@code code: message} 로, 아니면 잘라 낸 원문으로 요약한다. */
    private String describe(String body) {
        if (body.isBlank()) {
            return "(empty)";
        }
        try {
            return jsonMapper.readValue(body, PartnerErrorResponse.class).describe();
        } catch (JacksonException e) {
            // 명세와 다른 형식 — 원문을 남기는 게 협의에 더 쓸모 있다.
            return truncate(body);
        }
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
