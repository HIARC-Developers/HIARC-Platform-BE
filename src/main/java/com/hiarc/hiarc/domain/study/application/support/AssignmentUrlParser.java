package com.hiarc.hiarc.domain.study.application.support;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * 스터디장이 등록하는 LinearSolve 과제 URL 에서 과제 ID 를 뽑아낸다.
 *
 * <pre>
 * /team/events?study=&lt;studyId&gt;&amp;assignment=&lt;assignmentId&gt;   → assignment 값
 * /team/events?event=&lt;eventId&gt;                             → event 값
 * </pre>
 *
 * <p>값이 UUID 형태일 것을 <b>강제하지 않는다</b>. 명세가 아직 초안(v0.4)이고 {@code AssignmentSummary.id} 가 {@code String}
 * 이라, 여기서 UUID 파싱을 강제하면 명세가 조금만 흔들려도 과제 등록이 막힌다. 공백이 아닌 값이면 통과시킨다.
 *
 * <p>호스트·스킴도 검증하지 않는다 — 개발·운영 LinearSolve 도메인이 다를 수 있다.
 *
 * <p>파싱은 <b>과제 등록 시점에 1회</b> 수행한다. 채점 시점은 {@code @Async} 경로라 예외가 아무에게도 돌아가지 않는다.
 */
public final class AssignmentUrlParser {

    private static final String ASSIGNMENT_PARAM = "assignment";
    private static final String EVENT_PARAM = "event";

    private AssignmentUrlParser() {}

    /**
     * URL 에서 과제 ID 를 뽑는다.
     *
     * @throws GeneralException {@link ErrorStatus#INVALID_BOJ_PRACTICE_URL} — {@code assignment}·{@code event} 중
     *     어느 것도 없거나 값이 비어 있을 때
     */
    public static String parse(String url) {
        if (url == null || url.isBlank()) {
            throw new GeneralException(ErrorStatus.INVALID_BOJ_PRACTICE_URL);
        }

        String rawQuery = rawQueryOf(url);
        if (rawQuery == null || rawQuery.isBlank()) {
            throw new GeneralException(ErrorStatus.INVALID_BOJ_PRACTICE_URL);
        }

        String assignmentId = findParam(rawQuery, ASSIGNMENT_PARAM);
        if (assignmentId == null) {
            assignmentId = findParam(rawQuery, EVENT_PARAM);
        }
        if (assignmentId == null || assignmentId.isBlank()) {
            throw new GeneralException(ErrorStatus.INVALID_BOJ_PRACTICE_URL);
        }
        return assignmentId;
    }

    private static String rawQueryOf(String url) {
        try {
            // getQuery() 가 아니라 getRawQuery() 다 — 전자는 쿼리 전체를 먼저 디코드해서
            // 값 안에 인코딩된 '&'·'=' 가 구분자로 둔갑한다.
            return new URI(url.trim()).getRawQuery();
        } catch (URISyntaxException e) {
            throw new GeneralException(ErrorStatus.INVALID_BOJ_PRACTICE_URL);
        }
    }

    private static String findParam(String rawQuery, String name) {
        for (String pair : rawQuery.split("&")) {
            int separator = pair.indexOf('=');
            if (separator < 0) {
                continue;
            }
            if (!name.equals(decode(pair.substring(0, separator)))) {
                continue;
            }
            return decode(pair.substring(separator + 1)).trim();
        }
        return null;
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            // '%' 뒤가 16진수가 아닌 경우 등 — 잘못된 URL 로 본다.
            throw new GeneralException(ErrorStatus.INVALID_BOJ_PRACTICE_URL);
        }
    }
}
