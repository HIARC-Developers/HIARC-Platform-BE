package com.hiarc.hiarc.domain.rating.application.support;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 회원 커서로부터 {@code solved-stats} 조회 구간을 계산하는 순수 함수.
 *
 * <p>구간은 {@code [from, to)} 반개구간이고 <b>하나당 최대 1일</b>이다. 명세 §4.2 가 1일을 넘는 조회를 {@code 422} 로 거부하기 때문에,
 * 오래 밀린 커서는 여러 구간으로 나눠 순차 호출한다.
 *
 * <pre>
 * to   = now
 * from = max( cursor ?? 학기시작,  학기시작,  to - MAX_BACKFILL_DAYS )
 * </pre>
 *
 * <p><b>학기 시작으로 클램프하는 이유.</b> 커서가 현재 학기 시작보다 이르다는 것은 <b>학회원이 아니던 기간</b>이 구간에 들어온다는 뜻이다. 그 기간의
 * 풀이는 점수 대상이 아니다. 구 코드에는 이 클램프가 없었고 초기화 래치가 생애 1회였던 탓에, 한 학기 쉬었다 돌아온 회원은 비활동 기간 전량이 복귀 첫 틱에 점수로
 * 들어갔다 — 이 함수가 그 구멍을 닫는다.
 *
 * <p><b>{@link #MAX_BACKFILL_DAYS} 상한의 이유.</b> 클램프 후에도 구간이 길 수 있다(학기 초 가입 후 몇 달 뒤 첫 배치 등). 상한이 없으면 한
 * 회원 때문에 수백 번의 순차 호출이 일어나 레이트 리밋을 태운다. 초과분은 <b>버리고</b> 커서를 {@code to - 7일} 로 올린다 — 호출자가 그 사실을
 * {@code warn} 으로 남긴다.
 *
 * <p>스프링 없이 단위 테스트할 수 있도록 정적 함수로 둔다.
 */
public final class RatingCursorWindow {

    /** 한 번의 배치에서 소급 집계할 최대 일수. 이보다 오래된 구간은 버린다. */
    public static final int MAX_BACKFILL_DAYS = 7;

    /** 명세 §4.2 의 구간 최대 길이. 가드는 <b>정확히 1일인 구간을 통과시킨다</b>(초과분만 거부). */
    private static final Duration MAX_WINDOW = Duration.ofDays(1);

    private RatingCursorWindow() {}

    /**
     * 조회해야 할 구간 목록을 시간 순으로 만든다.
     *
     * @param cursor 마지막으로 집계를 마친 시각. {@code null} 이면 <b>아직 한 번도 집계하지 않았다</b>는 뜻이라 학기 시작부터 잡는다.
     * @param semesterStart 현재 학기 시작일. 이 날짜의 <b>자정</b>이 하한이다 — 06:00 서비스 데이트 경계를 쓰지 않는 이유는 아래 참고.
     * @param now 기준 시각. 마지막 구간의 {@code to} 가 된다.
     * @return 각 1일 이하인 구간들. 집계할 것이 없으면 <b>빈 목록</b>이다(커서가 이미 {@code now} 이상이거나 학기가 아직 시작되지 않은 경우).
     *     호출자는 빈 목록이면 API 를 호출하지 않는다.
     *     <p><b>학기 시작을 자정으로 잡는 이유.</b> 서비스 데이트 경계(06:00, {@code Rating.currentServiceDate()})는 <b>일일
     *     스트릭·점수 초기화</b>의 기준이지 학회원 자격의 기준이 아니다. 학기 첫날 00:00~06:00 에 푼 문제를 제외할 근거가 없고, 경계에서는 포함하는
     *     쪽이 회원에게 유리하다.
     */
    public static List<Window> windows(OffsetDateTime cursor, LocalDate semesterStart, OffsetDateTime now) {
        Objects.requireNonNull(semesterStart, "semesterStart");
        Objects.requireNonNull(now, "now");

        OffsetDateTime semesterStartAt = semesterStart.atStartOfDay().atOffset(now.getOffset());
        OffsetDateTime earliest = now.minusDays(MAX_BACKFILL_DAYS);

        OffsetDateTime from = cursor == null ? semesterStartAt : cursor;
        from = latestOf(from, semesterStartAt);
        from = latestOf(from, earliest);

        if (!from.isBefore(now)) {
            return List.of();
        }

        List<Window> windows = new ArrayList<>();
        OffsetDateTime windowStart = from;
        while (windowStart.isBefore(now)) {
            OffsetDateTime windowEnd = windowStart.plus(MAX_WINDOW);
            if (windowEnd.isAfter(now)) {
                windowEnd = now;
            }
            windows.add(new Window(windowStart, windowEnd));
            windowStart = windowEnd;
        }
        return List.copyOf(windows);
    }

    private static OffsetDateTime latestOf(OffsetDateTime a, OffsetDateTime b) {
        return a.isBefore(b) ? b : a;
    }

    /**
     * 조회 구간 {@code [from, to)}.
     *
     * <p>{@code to} 는 이 구간의 집계가 성공했을 때 커서가 전진할 지점이기도 하다.
     */
    public record Window(OffsetDateTime from, OffsetDateTime to) {}
}
