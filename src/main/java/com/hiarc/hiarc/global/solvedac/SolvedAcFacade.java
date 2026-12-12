package com.hiarc.hiarc.global.solvedac;

import com.hiarc.hiarc.global.solvedac.api.SolvedAcUserApi;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcActivityFeedResponse;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcMeResponse;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcUserResponse;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcAuthException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUserNotFoundException;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimiter;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * solved.ac API v4 의 도메인 진입점. 도메인 코드는 {@code api/} 의 HTTP 인터페이스와 {@code dto/} 를 직접 쓰지 않고 이 클래스만 부른다.
 *
 * <p>여기서 하는 일은 세 가지다.
 *
 * <ul>
 *   <li>사용자 토큰 없는 호출 전에 {@link SolvedAcRateLimiter} 에서 예산을 받는다. 목적({@link SolvedAcCallPurpose})은 호출자가 정한다
 *   <li>타임아웃·본문 파싱 실패를 {@link SolvedAcUnavailableException} 으로 바꾼다. 상태 코드별 변환은 {@code SolvedAcErrorHandler}
 *       가 이미 했다
 *   <li>응답을 검증해 이 패키지의 결과 타입으로 옮긴다. 필수 필드가 비면 0 이나 기본값으로 메우지 않고 {@link SolvedAcUnavailableException} 으로
 *       드러낸다. 조용히 틀린 점수가 쌓이는 것을 막기 위해서다
 * </ul>
 *
 * <p>모든 메서드는 {@link SolvedAcUserNotFoundException}, {@link SolvedAcRateLimitedException}, {@link
 * SolvedAcAuthException}, {@link SolvedAcUnavailableException} 중 하나로 실패한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SolvedAcFacade {

    /** 피드 {@code limit} 의 상한(명세). */
    public static final int MAX_FEED_LIMIT = 500;

    private static final int MAX_USER_TIER = 31;
    private static final int MAX_PROBLEM_LEVEL = 30;
    private static final String BEARER_PREFIX = "Bearer ";

    private final SolvedAcUserApi userApi;
    private final SolvedAcRateLimiter rateLimiter;

    /**
     * {@code GET /api/v4/me} — 사용자 토큰이 대표하는 계정.
     *
     * <p>사용자 토큰 요청이라 로컬 리미터를 거치지 않는다. 토큰은 이 호출에만 쓰고 어디에도 남기지 않는다.
     *
     * @param accessToken solved.ac 액세스 토큰({@code Bearer} 접두사 없이)
     */
    public SolvedAcAccount fetchMe(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("solved.ac 액세스 토큰이 비었다");
        }
        SolvedAcMeResponse response = call("GET /me", () -> userApi.getMe(BEARER_PREFIX + accessToken));
        if (response == null || response.id() == null || isBlank(response.handle())) {
            throw schemaMismatch("GET /me", "id 또는 handle 이 없다");
        }
        return new SolvedAcAccount(response.id(), response.handle());
    }

    /**
     * {@code GET /api/v4/users/{handle}} — 티어와 푼 문제 수.
     *
     * @throws SolvedAcUserNotFoundException 그 핸들의 사용자가 없을 때(핸들 변경)
     */
    public SolvedAcUser fetchUser(String handle, SolvedAcCallPurpose purpose) {
        requireHandle(handle);
        rateLimiter.acquire(purpose);
        SolvedAcUserResponse response = call("GET /users/{handle}", () -> userApi.getUser(handle));
        if (response == null || response.id() == null || isBlank(response.handle()) || response.solvedCount() == null) {
            throw schemaMismatch("GET /users/{handle}", "id, handle, solvedCount 중 빠진 값이 있다");
        }
        // tier 는 명세상 null 이 올 수 있고 Unrated 를 뜻한다. 빠진 값이 아니라 정의된 값이다.
        int tier = response.tier() == null ? 0 : response.tier();
        if (tier < 0 || tier > MAX_USER_TIER) {
            throw schemaMismatch("GET /users/{handle}", "tier 가 0~31 밖이다: " + tier);
        }
        return new SolvedAcUser(response.id(), response.handle(), tier, response.solvedCount());
    }

    /**
     * {@code GET /api/v4/users/{handle}/activity/feed} — 활동 피드 한 페이지(최신순).
     *
     * @param before 이전 페이지의 {@link SolvedAcFeedPage#nextCursor()}. 첫 페이지면 {@code null}
     * @param limit 1~{@value #MAX_FEED_LIMIT}
     * @throws SolvedAcUserNotFoundException 그 핸들의 사용자가 없을 때(핸들 변경)
     */
    public SolvedAcFeedPage fetchActivityFeed(String handle, String before, int limit, SolvedAcCallPurpose purpose) {
        requireHandle(handle);
        if (limit < 1 || limit > MAX_FEED_LIMIT) {
            throw new IllegalArgumentException("피드 limit 은 1~" + MAX_FEED_LIMIT + " 이어야 한다: " + limit);
        }
        rateLimiter.acquire(purpose);
        SolvedAcActivityFeedResponse response =
                call("GET /users/{handle}/activity/feed", () -> userApi.getActivityFeed(handle, before, limit));
        if (response == null || response.events() == null) {
            throw schemaMismatch("GET /users/{handle}/activity/feed", "events 가 없다");
        }
        List<SolvedAcFeedEvent> events = new ArrayList<>(response.events().size());
        for (SolvedAcActivityFeedResponse.Event event : response.events()) {
            events.add(toFeedEvent(event));
        }
        return new SolvedAcFeedPage(events, response.nextCursor());
    }

    private SolvedAcFeedEvent toFeedEvent(SolvedAcActivityFeedResponse.Event event) {
        String endpoint = "GET /users/{handle}/activity/feed";
        if (event == null || event.id() == null || event.type() == null || event.occurredAt() == null) {
            throw schemaMismatch(endpoint, "이벤트에 id, type, occurredAt 중 빠진 값이 있다");
        }
        SolvedAcFeedEvent.Type type = SolvedAcFeedEvent.Type.fromWire(event.type());
        Instant occurredAt = parseOccurredAt(endpoint, event.occurredAt());
        // 레이팅이 쓰지 않는 유형의 문제는 옮기지 않는다. 쓰지 않는 값의 형식 때문에 페이지 전체가 실패하지 않게 한다.
        if (!type.carriesProblem()) {
            return new SolvedAcFeedEvent(event.id(), type, occurredAt, null);
        }
        // 명세상 problem 은 모든 유형에서 null 일 수 있다(지워지거나 가려진 문제로 보인다). 페이지를 실패시키면 커서가 그 이벤트를 넘지
        // 못해 매 주기 같은 자리에서 멈추므로, 이벤트는 넘기고 문제만 비운다. 호출자는 점수를 매기지 않고 커서만 옮긴다.
        if (event.problem() == null) {
            log.warn("solved.ac 피드 {} 이벤트 {} 에 problem 이 없다 — 점수 없이 넘긴다", type, event.id());
            return new SolvedAcFeedEvent(event.id(), type, occurredAt, null);
        }
        return new SolvedAcFeedEvent(event.id(), type, occurredAt, toProblem(endpoint, event));
    }

    private SolvedAcProblem toProblem(String endpoint, SolvedAcActivityFeedResponse.Event event) {
        SolvedAcActivityFeedResponse.Problem problem = event.problem();
        if (problem.problemId() == null
                || problem.subId() == null
                || problem.level() == null
                || problem.givesNoRating() == null
                || problem.judgeIds() == null) {
            throw schemaMismatch(endpoint, event.type() + " 이벤트 " + event.id() + " 의 problem 에 빠진 값이 있다");
        }
        if (problem.level() < 0 || problem.level() > MAX_PROBLEM_LEVEL) {
            throw schemaMismatch(endpoint, "문제 level 이 0~30 밖이다: " + problem.level());
        }
        List<SolvedAcProblem.JudgeId> judgeIds =
                new ArrayList<>(problem.judgeIds().size());
        for (SolvedAcActivityFeedResponse.JudgeId judgeId : problem.judgeIds()) {
            if (judgeId == null || judgeId.ojId() == null || judgeId.problemId() == null || judgeId.subId() == null) {
                throw schemaMismatch(endpoint, "문제 " + problem.problemId() + " 의 judgeIds 에 빠진 값이 있다");
            }
            judgeIds.add(new SolvedAcProblem.JudgeId(judgeId.ojId(), judgeId.problemId(), judgeId.subId()));
        }
        return new SolvedAcProblem(
                problem.problemId(), problem.subId(), problem.level(), problem.givesNoRating(), judgeIds);
    }

    /** 오프셋이 붙은 ISO-8601 만 받는다. 오프셋 없는 시각을 서버 시간대로 짐작하면 하루 경계가 어긋날 수 있다. */
    private Instant parseOccurredAt(String endpoint, String raw) {
        try {
            return OffsetDateTime.parse(raw).toInstant();
        } catch (DateTimeParseException e) {
            throw schemaMismatch(endpoint, "occurredAt 형식을 읽을 수 없다: " + raw);
        }
    }

    /** HTTP 호출. 타임아웃·연결 실패·본문 파싱 실패는 {@code RestClientException} 으로 온다. 상태 코드 오류는 이미 SolvedAc 예외다. */
    private static <T> T call(String endpoint, Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException e) {
            log.warn("solved.ac {} 호출 실패: {}", endpoint, e.getClass().getSimpleName());
            throw new SolvedAcUnavailableException(e);
        }
    }

    private static void requireHandle(String handle) {
        if (isBlank(handle)) {
            throw new IllegalArgumentException("solved.ac 핸들이 비었다");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** 명세와 다른 응답. 기본값으로 메우지 않고 드러낸다. */
    private static SolvedAcUnavailableException schemaMismatch(String endpoint, String detail) {
        log.error("solved.ac 응답이 명세와 다르다: {} — {}", endpoint, detail);
        return new SolvedAcUnavailableException();
    }
}
