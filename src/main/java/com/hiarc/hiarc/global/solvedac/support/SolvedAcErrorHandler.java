package com.hiarc.hiarc.global.solvedac.support;

import com.hiarc.hiarc.global.solvedac.dto.SolvedAcErrorResponse;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcAuthException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUserNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * solved.ac 오류 응답을 예외 4종으로 바꾼다.
 *
 * <ul>
 *   <li>404 + 오류 봉투 → {@link SolvedAcUserNotFoundException}, INFO
 *   <li>429 → {@link SolvedAcRateLimitedException}({@code Retry-After}), WARN
 *   <li>401 · 403 → {@link SolvedAcAuthException}, ERROR
 *   <li>그 밖의 4xx · 5xx, 봉투 없는 404 → {@link SolvedAcUnavailableException}, WARN
 * </ul>
 *
 * <p><b>404 는 오류 봉투가 있을 때만 "사용자 없음" 이다.</b> solved.ac 명세는 404 에도 봉투를 준다. 봉투가 없는 404 는 경로나 프록시 문제라
 * 재시도 대상({@code Unavailable})으로 보낸다. 이를 "사용자 없음" 으로 받으면 멀쩡한 회원의 핸들이 바뀐 것으로 기록된다.
 *
 * <p>401·403 은 클라이언트 자격 증명이나 scope 문제라 사람이 고쳐야 하므로 여기서 바로 ERROR 를 남긴다. 그 밖의 실패는 이 예외를 처리하는 쪽(웹
 * 요청이면 {@code GlobalExceptionHandler}, 배치면 워커)이 레벨을 정한다.
 *
 * <p>응답 본문은 로그에 남기지 않는다. 봉투면 solved.ac 가 만든 {@code code: message} 만, 아니면 {@code Content-Type} 과 길이만 남긴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SolvedAcErrorHandler implements RestClient.ResponseSpec.ErrorHandler {

    private final JsonMapper jsonMapper;

    @Override
    public void handle(HttpRequest request, ClientHttpResponse response) throws IOException {
        int status = response.getStatusCode().value();
        String body = readBody(response);
        SolvedAcErrorResponse envelope = parseEnvelope(body);
        String summary = describe(envelope, body, response.getHeaders());
        boolean userToken = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION) != null;
        String path = request.getURI().getPath();

        switch (status) {
            case 404 -> {
                if (envelope != null) {
                    log.info("solved.ac 사용자 없음: [{}] {} {}", request.getMethod(), path, summary);
                    throw new SolvedAcUserNotFoundException();
                }
                log.warn("solved.ac 404 가 오류 봉투가 아니다(경로·프록시 확인 필요): [{}] {} {}", request.getMethod(), path, summary);
                throw new SolvedAcUnavailableException();
            }
            case 429 -> {
                Duration retryAfter = SolvedAcRetryAfter.parse(
                        response.getHeaders().getFirst(SolvedAcRetryAfter.HEADER), Instant.now());
                log.warn(
                        "solved.ac 요청 한도 초과: [{}] {} retryAfter={}ms userToken={} {}",
                        request.getMethod(),
                        path,
                        retryAfter.toMillis(),
                        userToken,
                        summary);
                throw new SolvedAcRateLimitedException(retryAfter);
            }
            case 401, 403 -> {
                log.error(
                        "solved.ac 인증 실패(클라이언트 자격 증명·scope 확인 필요): [{}] {} status={} userToken={} {}",
                        request.getMethod(),
                        path,
                        status,
                        userToken,
                        summary);
                throw new SolvedAcAuthException();
            }
            default -> {
                log.warn("solved.ac 호출 실패: [{}] {} status={} {}", request.getMethod(), path, status, summary);
                throw new SolvedAcUnavailableException();
            }
        }
    }

    /** solved.ac 오류 봉투로 읽는다. 형식이 다르거나 {@code error.code} 가 없으면 {@code null}. */
    private SolvedAcErrorResponse parseEnvelope(String body) {
        if (body.isBlank()) {
            return null;
        }
        try {
            SolvedAcErrorResponse parsed = jsonMapper.readValue(body, SolvedAcErrorResponse.class);
            return parsed == null || parsed.error() == null || parsed.error().code() == null ? null : parsed;
        } catch (JacksonException e) {
            return null;
        }
    }

    private static String describe(SolvedAcErrorResponse envelope, String body, HttpHeaders headers) {
        if (envelope != null) {
            return envelope.describe();
        }
        if (body.isBlank()) {
            return "(empty body)";
        }
        return "(non-envelope body contentType=" + headers.getFirst(HttpHeaders.CONTENT_TYPE) + " length="
                + body.length() + ")";
    }

    private static String readBody(ClientHttpResponse response) {
        try {
            return StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}
