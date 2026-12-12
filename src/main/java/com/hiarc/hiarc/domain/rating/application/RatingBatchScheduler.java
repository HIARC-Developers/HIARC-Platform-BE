package com.hiarc.hiarc.domain.rating.application;

import static java.util.stream.Collectors.toSet;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.application.support.RatingCursorWindow;
import com.hiarc.hiarc.domain.rating.application.support.RatingCursorWindow.Window;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.LegacySemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResult;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveHandles;
import com.hiarc.hiarc.global.properties.LinearSolvePartnerProperties;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 레이팅 15분 배치(구 레이팅 v2).
 *
 * <p><b>#196 부터 스케줄을 걸지 않는다.</b> 회원 신원이 {@code member_v3} 로 옮겨 가 구 테이블({@code rating_v2},
 * {@code season_score_v2}, {@code event_score_v2})에는 더 쓰지 않는다. 클래스와 메서드는 레이팅 갱신 큐(#197)가 대체하며 지울 때까지 남겨
 * 둔다. 그사이 개발 서버의 레이팅은 갱신되지 않는다.
 *
 * <p>구조는 구 {@code RatingSchedulerService} 의 <b>인메모리 큐 + 5초 폴링</b>을 대체한다. 구 방식은 30분마다 전원을 큐 2개에 다시
 * 적재하고 5초에 1건씩 소비했다 — 30분당 약 360건이라 <b>승인 회원이 360명을 넘으면 큐가 단조 증가하다 1200 캡에서 조용히 누락</b>됐다. 배치 API 는
 * 한 번에 200명을 처리하므로 큐 자체가 필요 없다.
 *
 * <p><b>트랜잭션 경계.</b> 이 클래스의 스케줄 메서드는 {@code @Transactional} 이 아니다. 외부 호출이 트랜잭션 안에 있으면 네트워크 지연만큼 DB
 * 커넥션을 붙잡는다. 반영은 {@link RatingV2ScoreService} 의 메서드 단위 트랜잭션에서 일어나고, 그 덕에 <b>한 회원의 실패가 나머지를 말아먹지
 * 않는다</b>.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingBatchScheduler {

    private static final List<MemberRole> TARGET_ROLES = List.of(MemberRole.REGULAR, MemberRole.ADMIN);

    private final SemesterQueryService semesterQueryService;
    private final LegacySemesterMemberRepository legacySemesterMemberRepository;
    private final LinearSolvePartnerService partnerService;
    private final RatingV2ScoreService ratingV2ScoreService;
    private final RatingV2Repository ratingV2Repository;
    private final LinearSolvePartnerProperties partnerProperties;

    /**
     * 15분 배치의 단일 진입점.
     *
     * <p>티어를 먼저 갱신하고 점수를 반영한다. <b>순서가 의미를 갖는다</b> — 시즌 디비전 스냅샷은 첫 티어 관측 시점에 확정되므로
     * ({@link RatingV2ScoreService#updateTier}), 점수 반영이 먼저 돌면 아직 {@code UNRATED} 인 티어로 디비전이 굳을 수 있다.
     * {@code @Scheduled} 를 두 메서드에 각각 달면 실행 순서가 스케줄러 풀에 맡겨지므로 한 진입점에서 순차 호출한다.
     *
     * <p>둘을 서로 격리한다. 티어 갱신이 통째로 실패해도 점수 반영은 돌아야 한다 — 서로 다른 API 이고 실패 원인도 다르다.
     */
    public void refreshRatings() {
        try {
            refreshTiers();
        } catch (RuntimeException e) {
            log.error("레이팅 티어 배치가 예상치 못하게 실패했다. 점수 배치는 계속 진행한다.", e);
        }
        try {
            refreshScores();
        } catch (RuntimeException e) {
            log.error("레이팅 점수 배치가 예상치 못하게 실패했다. 다음 틱에 재시도한다.", e);
        }
    }

    /**
     * 현재 학기 학회원의 티어를 갱신한다.
     *
     * <p><b>왜 도메인이 직접 자르는가.</b> 파사드의 {@code fetchTiers} 는 {@code solved-stats} 와 달리 <b>분할 병합을 하지
     * 않는다</b> — 200명을 넘기면 {@code LINEARSOLVE_TOO_MANY_HANDLES} 를 던진다. 명단이 너무 크다는 사실을 조용한 다중 호출로 감추지
     * 않겠다는 의도된 설계라 파사드를 고치지 않고, 학회 규모가 200명을 넘을 때를 대비해 여기서 자른다.
     */
    public void refreshTiers() {
        Semester semester = semesterQueryService.getCurrentSemester().orElse(null);
        if (semester == null) {
            // 학기 전환 중에는 정상적으로 발생한다. 예외로 만들면 15분마다 스택트레이스만 쌓인다.
            log.info("레이팅 티어 배치: 진행 중인 학기가 없어 건너뛴다.");
            return;
        }

        Map<String, LegacySemesterMember> byHandle = targetMembersByNormalizedHandle(semester);
        if (byHandle.isEmpty()) {
            log.info("레이팅 티어 배치: 대상 학회원이 없어 건너뛴다.");
            return;
        }

        List<String> handles = List.copyOf(byHandle.keySet());
        int updated = 0;
        for (List<String> chunk : chunk(handles)) {
            updated += refreshTierChunk(chunk, byHandle);
        }
        log.info("레이팅 티어 배치 완료: 대상 {}명 중 {}명 갱신.", handles.size(), updated);
    }

    /** @return 이 청크에서 실제로 갱신한 인원 수 */
    private int refreshTierChunk(List<String> chunk, Map<String, LegacySemesterMember> byHandle) {
        List<PartnerUserResponse> responses;
        try {
            responses = partnerService.fetchTiers(chunk);
        } catch (RuntimeException e) {
            // 청크 단위로 격리한다. 레이트 리밋이든 스키마 불일치든 다음 틱에 다시 시도된다.
            log.error("레이팅 티어 배치: {}건 청크 조회 실패. 다음 틱에 재시도한다.", chunk.size(), e);
            return 0;
        }

        int updated = 0;
        for (PartnerUserResponse response : responses) {
            if (updateOne(response, byHandle)) {
                updated++;
            }
        }
        logMissing(chunk, responses);
        return updated;
    }

    private boolean updateOne(PartnerUserResponse response, Map<String, LegacySemesterMember> byHandle) {
        if (response == null || !StringUtils.hasText(response.handle())) {
            log.warn("레이팅 티어 배치: 핸들 없는 응답을 건너뛴다.");
            return false;
        }

        LegacySemesterMember semesterMember = byHandle.get(normalize(response.handle()));
        if (semesterMember == null) {
            // 응답 핸들이 우리 명단에 없다 — 파트너 쪽 팀 구성이 어긋났다는 신호다.
            log.warn("레이팅 티어 배치: 명단에 없는 핸들 응답 handle={}", response.handle());
            return false;
        }
        if (response.tier() == null || response.tier().level() == null) {
            log.warn("레이팅 티어 배치: 티어가 비어 있는 응답 handle={}", response.handle());
            return false;
        }

        try {
            ratingV2ScoreService.updateTier(
                    semesterMember, Tier.getTier(response.tier().level()));
            return true;
        } catch (RuntimeException e) {
            // 회원 단위로 격리한다 — 한 명의 실패가 나머지 199명을 막지 않는다.
            log.warn("레이팅 티어 배치: 갱신 실패 handle={}", response.handle(), e);
            return false;
        }
    }

    /**
     * 현재 학기 학회원의 풀이 점수를 반영한다.
     *
     * <p><b>커서로 그룹핑하는 이유.</b> {@code solved-stats} 는 한 번의 호출에 <b>하나의 구간</b>만 받는다. 커서가 같은 회원끼리 묶으면
     * 그들의 구간이 동일하므로 한 번에 조회할 수 있다. 정상 상태에서는 전원이 직전 틱에 같은 시각으로 전진해 있어 <b>그룹 1개 = 호출 1회</b>다. 신규
     * 가입자(커서 {@code null})와 복귀 회원만 별도 그룹이 된다.
     *
     * <p><b>순간(instant)으로 묶는다.</b> {@code OffsetDateTime.equals} 는 오프셋까지 비교하므로 같은 시각이 다른 표현으로 저장되면
     * 그룹이 쪼개져 호출이 늘어난다.
     */
    public void refreshScores() {
        Semester semester = semesterQueryService.getCurrentSemester().orElse(null);
        if (semester == null) {
            log.info("레이팅 점수 배치: 진행 중인 학기가 없어 건너뛴다.");
            return;
        }

        Map<String, LegacySemesterMember> byHandle = targetMembersByNormalizedHandle(semester);
        if (byHandle.isEmpty()) {
            log.info("레이팅 점수 배치: 대상 학회원이 없어 건너뛴다.");
            return;
        }

        OffsetDateTime now = OffsetDateTime.now();
        Map<Instant, List<String>> groups = groupHandlesByCursor(byHandle);
        for (Map.Entry<Instant, List<String>> group : groups.entrySet()) {
            OffsetDateTime cursor =
                    group.getKey() == null ? null : group.getKey().atOffset(now.getOffset());
            refreshScoreGroup(group.getValue(), byHandle, cursor, semester.getStartDate(), now);
        }
    }

    /** 커서가 같은 회원끼리 묶는다. 키가 {@code null} 인 그룹은 "아직 한 번도 집계하지 않은" 회원들이다. */
    private Map<Instant, List<String>> groupHandlesByCursor(Map<String, LegacySemesterMember> byHandle) {
        Map<Instant, List<String>> groups = new LinkedHashMap<>();
        List<RatingV2> ratings = ratingV2Repository.findAllByMemberIn(
                byHandle.values().stream().map(LegacySemesterMember::getMember).toList());

        Map<Long, Instant> cursorByMemberId = new LinkedHashMap<>();
        for (RatingV2 rating : ratings) {
            cursorByMemberId.put(
                    rating.getMember().getId(),
                    rating.getStatsCursorAt() == null
                            ? null
                            : rating.getStatsCursorAt().toInstant());
        }

        for (Map.Entry<String, LegacySemesterMember> entry : byHandle.entrySet()) {
            Long memberId = entry.getValue().getMember().getId();
            if (!cursorByMemberId.containsKey(memberId)) {
                // RatingV2 가 없는 회원. V10 백필과 MemberService 배선이 있으면 나오지 않아야 한다.
                log.warn("레이팅 점수 배치: RatingV2 가 없는 회원을 건너뛴다. memberId={}", memberId);
                continue;
            }
            groups.computeIfAbsent(cursorByMemberId.get(memberId), key -> new ArrayList<>())
                    .add(entry.getKey());
        }
        return groups;
    }

    /**
     * 한 그룹(= 커서가 같은 회원들)의 구간을 순서대로 조회해 반영한다.
     *
     * <p><b>실패한 회원은 그 그룹의 남은 구간에서도 제외한다 — 요청 명단에서도 뺀다.</b> 구간이 여러 개일 때, 1일차에 빠진 회원을 2일차에 반영하면
     * 커서가 2일차 끝으로 전진해 <b>1일차가 영구히 건너뛰어진다</b>. 점수가 조용히 사라지는 경로라 반드시 막아야 한다. 요청 명단에서 빼는 이유는
     * 낭비다 — LinearSolve 가 모르는 핸들을 계속 실으면 남은 구간 수만큼 같은 미확인 경고와 호출이 반복된다(커서 null 회원이면 틱마다 백필 상한
     * 7일치 전부). 전원이 빠지면 남은 구간은 조회하지 않는다. 제외된 회원은 커서가 그대로라 다음 틱에 처음부터 다시 시도된다.
     */
    private void refreshScoreGroup(
            List<String> handles,
            Map<String, LegacySemesterMember> byHandle,
            OffsetDateTime cursor,
            LocalDate semesterStart,
            OffsetDateTime now) {

        List<Window> windows = RatingCursorWindow.windows(cursor, semesterStart, now);
        if (windows.isEmpty()) {
            return;
        }
        if (windows.size() > 1) {
            log.info("레이팅 점수 배치: 커서 {} 그룹 {}명을 {}개 구간으로 나눠 조회한다.", cursor, handles.size(), windows.size());
        }

        Set<String> stalled = new HashSet<>();
        for (int i = 0; i < windows.size(); i++) {
            List<String> active =
                    handles.stream().filter(handle -> !stalled.contains(handle)).toList();
            if (active.isEmpty()) {
                log.info("레이팅 점수 배치: 그룹 전원이 제외되어 남은 구간 {}개를 건너뛴다.", windows.size() - i);
                return;
            }

            Window window = windows.get(i);
            SolvedStatsResult result;
            try {
                result = partnerService.fetchSolvedStats(active, window.from(), window.to());
            } catch (RuntimeException e) {
                // 그룹 전체의 커서를 그대로 둔다 — 명세 §4.2 가 재조회 시 값 불변을 보장하므로 재시도가 안전하다.
                log.error(
                        "레이팅 점수 배치: {}명 그룹 구간 [{}, {}) 조회 실패. 커서를 유지한다.", active.size(), window.from(), window.to(), e);
                return;
            }

            Map<String, UserSolvedStats> users = normalizeKeys(result.users());
            Set<String> missing = normalizeAll(result.missingHandles());

            for (String handle : active) {
                if (missing.contains(handle)) {
                    // 커서를 전진시키지 않는다. 이 구간을 건너뛰면 그 기간의 풀이가 영영 반영되지 않는다.
                    log.warn("레이팅 점수 배치: LinearSolve 가 모르는 핸들이라 커서를 유지한다. handle={}", handle);
                    stalled.add(handle);
                    continue;
                }
                try {
                    ratingV2ScoreService.applySolvedStats(byHandle.get(handle), users.get(handle), window.to());
                } catch (RuntimeException e) {
                    log.warn("레이팅 점수 배치: 반영 실패로 커서를 유지한다. handle={}", handle, e);
                    stalled.add(handle);
                }
            }
        }
    }

    private static Map<String, UserSolvedStats> normalizeKeys(Map<String, UserSolvedStats> users) {
        if (users == null) {
            return Map.of();
        }
        Map<String, UserSolvedStats> normalized = new LinkedHashMap<>();
        users.forEach((handle, stats) -> {
            if (StringUtils.hasText(handle)) {
                normalized.put(normalize(handle), stats);
            }
        });
        return normalized;
    }

    private static Set<String> normalizeAll(List<String> handles) {
        if (handles == null) {
            return Set.of();
        }
        return handles.stream()
                .filter(StringUtils::hasText)
                .map(RatingBatchScheduler::normalize)
                .collect(toSet());
    }

    /**
     * 06:00 일일 초기화. 구 {@code RatingSchedulerService} 에서 <b>그대로</b> 옮겨 왔다.
     *
     * <p>외부 API 와 무관하게 {@code dailyScore} 와 {@code Streak} 4개 컬럼만 SET 하는 내부 작업이다. #196 부터는 구 테이블에 쓰지 않으므로
     * 이 크론도 멈췄고, #197 이 대상을 {@code rating_v3} 로 바꿔 다시 건다.
     *
     * <p>대상은 {@code rating_v2} 다. 구 {@code rating} 테이블은 아카이브라 더 이상 갱신하지 않는다.
     *
     * <p>서비스 일자 계산({@code Rating.currentServiceDate()})은 구 엔티티에 그대로 둔다 — 06:00 경계 규칙은 v1/v2 공통이고,
     * 복제하면 두 벌이 갈라진다.
     */
    @Transactional
    public void resetDailyStatus() {
        ratingV2Repository.resetAllDailyScoreAndStreak(Rating.currentServiceDate());
    }

    private void logMissing(List<String> requested, List<PartnerUserResponse> responses) {
        List<String> answered = responses.stream()
                .filter(response -> response != null && StringUtils.hasText(response.handle()))
                .map(response -> normalize(response.handle()))
                .toList();
        List<String> missing =
                requested.stream().filter(handle -> !answered.contains(handle)).toList();
        if (!missing.isEmpty()) {
            log.warn("레이팅 티어 배치: 응답에 없는 핸들 {}건: {}", missing.size(), missing);
        }
    }

    /**
     * 갱신 대상을 <b>정규화 핸들</b>로 색인한다.
     *
     * <p>대소문자를 낮춰 담는 이유: LinearSolve 는 조회를 대소문자 무관으로 받고 응답에는 <b>정규화된 핸들</b>을 준다. 요청에 보낸 문자열과 응답의
     * 문자열이 다를 수 있어, 그대로 비교하면 되매기기에 실패한다. 이슈 1 이 애플리케이션을 {@code IgnoreCase} 로 일원화했고 V7 이
     * {@code lower(linear_solve_handle)} 유니크 인덱스로 DB 축까지 맞춰 뒀으므로 소문자 키는 회원과 1:1 이다.
     *
     * <p>핸들이 없는 회원(OIDC 이전 계정 등)은 조회할 방법이 없어 제외한다.
     *
     * <p><b>V14 가 접두사를 붙인 레거시 Google 회원도 제외한다</b>({@link LinearSolveHandles}). 그 값은 LinearSolve 계정이
     * 아니라 중복 판정을 무력화하려고 만든 표식이고, 보내면 <b>요청 전체가 {@code 422} 로 거부되어</b> 같은 청크의 정상
     * 핸들까지 함께 잃는다. 이들은 도달 불가능한 고아 행이라 재가입·수동 병합 전까지 갱신 대상이 될 수 없다.
     */
    private Map<String, LegacySemesterMember> targetMembersByNormalizedHandle(Semester semester) {
        List<LegacySemesterMember> members = legacySemesterMemberRepository.findAllWithMemberBySemesterAndRoles(
                semester, ApplicationStatus.APPROVED, TARGET_ROLES);

        Map<String, LegacySemesterMember> byHandle = new LinkedHashMap<>();
        int withoutHandle = 0;
        int legacyPrefixed = 0;
        for (LegacySemesterMember semesterMember : members) {
            String handle = semesterMember.getMember().getHandle();
            if (!StringUtils.hasText(handle)) {
                withoutHandle++;
                continue;
            }
            // 회원마다 로그를 남기지 않는다 — 15분마다 수백 줄이 쌓인다. 아래에서 건수만 집계한다.
            if (LinearSolveHandles.isLegacyGooglePrefixed(handle)) {
                legacyPrefixed++;
                continue;
            }
            byHandle.putIfAbsent(normalize(handle), semesterMember);
        }
        if (withoutHandle > 0) {
            log.info("레이팅 배치: 핸들이 없어 제외한 학회원 {}명.", withoutHandle);
        }
        if (legacyPrefixed > 0) {
            // 배치가 죽은 것으로 오독되지 않도록 남은 대상 수를 함께 보여 준다.
            log.info("레이팅 배치: 레거시 Google 접두사 핸들이라 제외한 학회원 {}명. 남은 대상 {}명.", legacyPrefixed, byHandle.size());
        }
        return byHandle;
    }

    private List<List<String>> chunk(List<String> handles) {
        int size = partnerProperties.maxHandlesPerRequest();
        List<List<String>> chunks = new ArrayList<>();
        for (int start = 0; start < handles.size(); start += size) {
            chunks.add(handles.subList(start, Math.min(start + size, handles.size())));
        }
        return chunks;
    }

    private static String normalize(String handle) {
        return handle.toLowerCase(Locale.ROOT);
    }
}
