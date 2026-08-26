package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.application.support.RatingCursorWindow;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerTierDto;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.linearsolve.dto.ProblemTierStat;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResult;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * {@link RatingBatchScheduler#refreshTiers()} 통합 테스트.
 *
 * <p>실호출은 {@code IntegrationTestSupport} 의 {@code @MockitoBean LinearSolvePartnerService} 가 막는다 —
 * {@code LINEARSOLVE_PARTNER_BASE_URL} 이 아직 비어 있어 이 브랜치는 실호출 없이 완주한다.
 *
 * <p>가장 중요한 케이스는 {@link #splitsIntoChunksOfTwoHundred()} 다. 파사드의 {@code fetchTiers} 는 <b>분할하지 않고</b>
 * 200명 초과 시 예외를 던지므로, 200명 경계를 넘는 순간 도메인이 자르지 않으면 배치 전체가 죽는다.
 */
class RatingBatchSchedulerTest extends IntegrationTestSupport {

    @Autowired
    private RatingBatchScheduler scheduler;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterMemberRepository semesterMemberRepository;

    @Autowired
    private RatingV2Repository ratingV2Repository;

    @PersistenceContext
    private EntityManager em;

    private Semester currentSemester() {
        return semesterRepository.save(SemesterFixture.inProgress());
    }

    /** 승인 학회원 {@code count} 명을 만든다. 핸들은 {@code m{i}_handle}. */
    private List<Member> approvedMembers(Semester semester, int count) {
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Member member = memberRepository.save(MemberFixture.regularNamed("m" + i));
            ratingV2Repository.save(RatingV2.createFor(member));
            semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, member));
            members.add(member);
        }
        return members;
    }

    private static PartnerUserResponse response(String handle, Tier tier) {
        return new PartnerUserResponse(handle, new PartnerTierDto(tier.getLevel(), tier.getTier(), null), 0, null);
    }

    @Test
    @DisplayName("250명이면 fetchTiers 를 200 + 50 으로 두 번 나눠 호출한다")
    void splitsIntoChunksOfTwoHundred() {
        Semester semester = currentSemester();
        approvedMembers(semester, 250);
        when(linearSolvePartnerService.fetchTiers(anyList())).thenReturn(List.of());

        scheduler.refreshTiers();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(linearSolvePartnerService, org.mockito.Mockito.times(2)).fetchTiers(captor.capture());
        assertThat(captor.getAllValues())
                .as("파사드는 분할하지 않는다 — 200명을 넘겨 보내면 LINEARSOLVE_TOO_MANY_HANDLES 로 배치 전체가 죽는다")
                .extracting(List::size)
                .containsExactly(200, 50);
    }

    @Test
    @DisplayName("V14 가 접두사를 붙인 레거시 Google 핸들은 전송 목록에서 빠진다")
    void excludesLegacyGooglePrefixedHandles() {
        // 접두사 핸들을 그대로 보내면 대괄호 때문에 요청 형식 검증에서 걸려 422 가 되고,
        // 같은 청크에 실린 정상 핸들까지 함께 실패한다 — 2026-08-23 운영 장애의 원인이다.
        Semester semester = currentSemester();
        List<Member> normal = approvedMembers(semester, 2);
        Member legacy = memberRepository.save(MemberFixture.regularNamed("[GOOGLE]legacy"));
        ratingV2Repository.save(RatingV2.createFor(legacy));
        semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, legacy));
        when(linearSolvePartnerService.fetchTiers(anyList())).thenReturn(List.of());

        scheduler.refreshTiers();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(linearSolvePartnerService).fetchTiers(captor.capture());
        assertThat(captor.getValue())
                .as("정상 핸들만 남아야 한다 — 하나라도 섞이면 청크 전체가 422 로 죽는다")
                .containsExactlyInAnyOrderElementsOf(normal.stream()
                        .map(m -> m.getLinearSolveHandle().toLowerCase(Locale.ROOT))
                        .toList());
    }

    @Test
    @DisplayName("대상이 전부 레거시 접두사 핸들이면 파트너 API 를 아예 호출하지 않는다")
    void skipsCallWhenEveryHandleIsLegacyPrefixed() {
        Semester semester = currentSemester();
        Member legacy = memberRepository.save(MemberFixture.regularNamed("[GOOGLE]onlyone"));
        ratingV2Repository.save(RatingV2.createFor(legacy));
        semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, legacy));

        scheduler.refreshTiers();

        verify(linearSolvePartnerService, never()).fetchTiers(anyList());
    }

    @Test
    @DisplayName("200명이면 한 번만 호출한다 — 경계에서 쪼개지 않는다")
    void doesNotSplitAtExactlyTwoHundred() {
        Semester semester = currentSemester();
        approvedMembers(semester, 200);
        when(linearSolvePartnerService.fetchTiers(anyList())).thenReturn(List.of());

        scheduler.refreshTiers();

        verify(linearSolvePartnerService, org.mockito.Mockito.times(1)).fetchTiers(anyList());
    }

    @Test
    @DisplayName("응답 티어가 RatingV2 에 반영된다")
    void appliesTierFromResponse() {
        Semester semester = currentSemester();
        Member member = approvedMembers(semester, 1).getFirst();
        when(linearSolvePartnerService.fetchTiers(anyList()))
                .thenReturn(List.of(response(member.getLinearSolveHandle(), Tier.PLATINUM_5)));

        scheduler.refreshTiers();

        RatingV2 rating = ratingV2Repository.findByMember(member).orElseThrow();
        assertThat(rating.getTier()).isEqualTo(Tier.PLATINUM_5);
        assertThat(rating.getDivision()).isEqualTo(Division.DIV_1);
    }

    @Test
    @DisplayName("응답 핸들의 대소문자가 달라도 회원에 되매긴다")
    void matchesHandleIgnoringCase() {
        Semester semester = currentSemester();
        Member member = approvedMembers(semester, 1).getFirst();
        String shouted = member.getLinearSolveHandle().toUpperCase(Locale.ROOT);
        when(linearSolvePartnerService.fetchTiers(anyList())).thenReturn(List.of(response(shouted, Tier.GOLD_5)));

        scheduler.refreshTiers();

        assertThat(ratingV2Repository.findByMember(member).orElseThrow().getTier())
                .as("LinearSolve 는 응답에 정규화된 핸들을 준다 — 그대로 비교하면 되매기기에 실패한다")
                .isEqualTo(Tier.GOLD_5);
    }

    @Test
    @DisplayName("명단에 없는 핸들 응답은 무시하고 나머지를 처리한다")
    void ignoresUnknownHandles() {
        Semester semester = currentSemester();
        Member member = approvedMembers(semester, 1).getFirst();
        when(linearSolvePartnerService.fetchTiers(anyList()))
                .thenReturn(
                        List.of(response("모르는핸들", Tier.RUBY_1), response(member.getLinearSolveHandle(), Tier.GOLD_5)));

        scheduler.refreshTiers();

        assertThat(ratingV2Repository.findByMember(member).orElseThrow().getTier())
                .isEqualTo(Tier.GOLD_5);
    }

    @Test
    @DisplayName("티어가 비어 있는 응답은 건너뛴다")
    void skipsResponseWithoutTier() {
        Semester semester = currentSemester();
        Member member = approvedMembers(semester, 1).getFirst();
        when(linearSolvePartnerService.fetchTiers(anyList()))
                .thenReturn(List.of(new PartnerUserResponse(member.getLinearSolveHandle(), null, 0, null)));

        scheduler.refreshTiers();

        assertThat(ratingV2Repository.findByMember(member).orElseThrow().getTier())
                .isEqualTo(Tier.UNRATED);
    }

    @Test
    @DisplayName("호출이 실패해도 예외를 밖으로 내지 않는다 — 다음 틱에 재시도된다")
    void swallowsChunkFailure() {
        Semester semester = currentSemester();
        approvedMembers(semester, 1);
        when(linearSolvePartnerService.fetchTiers(anyList())).thenThrow(new IllegalStateException("rate limited"));

        scheduler.refreshTiers();
        // 예외가 전파되면 스케줄러 스레드에서 스택트레이스만 남고 다음 대상이 처리되지 않는다.
    }

    @Test
    @DisplayName("진행 중인 학기가 없으면 호출하지 않는다")
    void skipsWhenNoCurrentSemester() {
        scheduler.refreshTiers();

        verify(linearSolvePartnerService, never()).fetchTiers(anyList());
    }

    @Test
    @DisplayName("대상 학회원이 없으면 호출하지 않는다 — 빈 호출은 쿼터만 쓴다")
    void skipsWhenNoTargets() {
        currentSemester();

        scheduler.refreshTiers();

        verify(linearSolvePartnerService, never()).fetchTiers(anyList());
    }

    // --- refreshScores ---

    /** 커서를 지정해 승인 학회원 하나를 만든다. */
    private Member memberWithCursor(Semester semester, String name, OffsetDateTime cursor) {
        Member member = memberRepository.save(MemberFixture.regularNamed(name));
        RatingV2 rating = RatingV2.createFor(member);
        rating.advanceCursorTo(cursor);
        ratingV2Repository.save(rating);
        semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, member));
        return member;
    }

    private static SolvedStatsResult solved(String handle, Tier tier, int count) {
        return new SolvedStatsResult(
                Map.of(
                        handle,
                        new UserSolvedStats(
                                count,
                                List.of(new ProblemTierStat(new PartnerTierDto(tier.getLevel(), "t", null), count)))),
                List.of());
    }

    private OffsetDateTime cursorOf(Member member) {
        return ratingV2Repository.findByMember(member).orElseThrow().getStatsCursorAt();
    }

    @Test
    @DisplayName("전원 커서가 같으면 fetchSolvedStats 를 한 번만 호출한다 — 정상 상태")
    void singleCallWhenAllCursorsMatch() {
        Semester semester = currentSemester();
        OffsetDateTime cursor = OffsetDateTime.now().minusMinutes(15);
        memberWithCursor(semester, "a", cursor);
        memberWithCursor(semester, "b", cursor);
        memberWithCursor(semester, "c", cursor);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of()));

        scheduler.refreshScores();

        verify(linearSolvePartnerService, org.mockito.Mockito.times(1)).fetchSolvedStats(anyList(), any(), any());
    }

    @Test
    @DisplayName("커서가 2종이면 그룹마다 한 번씩, 총 두 번 호출한다")
    void oneCallPerCursorGroup() {
        Semester semester = currentSemester();
        // 같은 그룹은 같은 인스턴스를 넘겨야 한다 — now() 를 두 번 부르면 나노초 차이로 그룹이 갈린다.
        OffsetDateTime recent = OffsetDateTime.now().minusMinutes(15);
        memberWithCursor(semester, "a", recent);
        memberWithCursor(semester, "b", recent);
        memberWithCursor(semester, "c", OffsetDateTime.now().minusMinutes(40));
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of()));

        scheduler.refreshScores();

        verify(linearSolvePartnerService, org.mockito.Mockito.times(2)).fetchSolvedStats(anyList(), any(), any());
    }

    @Test
    @DisplayName("점수가 반영되고 커서가 구간 끝으로 전진한다")
    void appliesScoreAndAdvancesCursor() {
        Semester semester = currentSemester();
        OffsetDateTime cursor = OffsetDateTime.now().minusMinutes(15);
        Member member = memberWithCursor(semester, "a", cursor);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(solved(member.getLinearSolveHandle(), Tier.GOLD_5, 2));

        scheduler.refreshScores();

        RatingV2 rating = ratingV2Repository.findByMember(member).orElseThrow();
        assertThat(rating.getTotalScore()).isEqualTo(Tier.GOLD_5.getTierRating() * 2);
        assertThat(rating.getStatsCursorAt()).isAfter(cursor);
    }

    @Test
    @DisplayName("missingHandles 회원은 커서가 전진하지 않는다 — 그 구간을 건너뛰면 풀이가 영영 반영되지 않는다")
    void missingHandleKeepsCursor() {
        Semester semester = currentSemester();
        OffsetDateTime cursor = OffsetDateTime.now().minusMinutes(15);
        Member missing = memberWithCursor(semester, "missing", cursor);
        Member present = memberWithCursor(semester, "present", cursor);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of(missing.getLinearSolveHandle())));

        scheduler.refreshScores();

        assertThat(cursorOf(missing)).isEqualTo(cursor);
        assertThat(cursorOf(present)).as("한 명이 빠져도 나머지는 정상 반영된다").isAfter(cursor);
    }

    @Test
    @DisplayName("호출이 실패하면 그룹 전원의 커서가 그대로다 — 다음 틱에 재시도된다")
    void failureKeepsEveryCursor() {
        Semester semester = currentSemester();
        OffsetDateTime cursor = OffsetDateTime.now().minusMinutes(15);
        Member a = memberWithCursor(semester, "a", cursor);
        Member b = memberWithCursor(semester, "b", cursor);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenThrow(new IllegalStateException("rate limited"));

        scheduler.refreshScores();

        assertThat(cursorOf(a)).isEqualTo(cursor);
        assertThat(cursorOf(b)).isEqualTo(cursor);
    }

    @Test
    @DisplayName("여러 구간 중 앞 구간에서 빠진 회원은 뒤 구간에서도 제외된다 — 구간이 조용히 건너뛰어지는 것을 막는다")
    void stalledMemberIsExcludedFromLaterWindows() {
        Semester semester = currentSemester();
        OffsetDateTime cursor = OffsetDateTime.now().minusDays(2); // 구간 2개
        Member member = memberWithCursor(semester, "a", cursor);
        String handle = member.getLinearSolveHandle();
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(
                        new SolvedStatsResult(Map.of(), List.of(handle)), // 1일차: 빠짐
                        solved(handle, Tier.GOLD_5, 5)); // 2일차: 응답 있음

        scheduler.refreshScores();

        RatingV2 rating = ratingV2Repository.findByMember(member).orElseThrow();
        assertThat(rating.getStatsCursorAt())
                .as("2일차만 반영하면 커서가 2일차 끝으로 뛰어 1일차가 영구히 건너뛰어진다")
                .isEqualTo(cursor);
        assertThat(rating.getTotalScore()).isZero();
    }

    @Test
    @DisplayName("전원이 미확인 핸들이면 남은 구간을 조회하지 않는다 — 죽은 핸들이 구간 수만큼 호출을 반복하지 않는다")
    void stopsQueryingWindowsWhenEveryHandleIsStalled() {
        Semester semester = currentSemester(); // 커서 null → 7일 상한 → 구간 7개
        Member member = memberWithCursor(semester, "dead", null);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of(member.getLinearSolveHandle())));

        scheduler.refreshScores();

        verify(linearSolvePartnerService, org.mockito.Mockito.times(1)).fetchSolvedStats(anyList(), any(), any());
        assertThat(cursorOf(member)).as("커서가 그대로라 다음 틱에 처음부터 다시 시도된다").isNull();
    }

    @Test
    @DisplayName("앞 구간에서 빠진 회원은 뒤 구간의 요청 명단에서도 빠진다 — 미확인 경고가 구간마다 반복되지 않는다")
    void excludesStalledHandleFromLaterWindowRequests() {
        Semester semester = currentSemester();
        OffsetDateTime cursor = OffsetDateTime.now().minusDays(2);
        Member dead = memberWithCursor(semester, "dead", cursor);
        Member alive = memberWithCursor(semester, "alive", cursor);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of(dead.getLinearSolveHandle())));

        scheduler.refreshScores();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> requested = ArgumentCaptor.forClass(List.class);
        verify(linearSolvePartnerService, org.mockito.Mockito.atLeast(2))
                .fetchSolvedStats(requested.capture(), any(), any());

        List<List<String>> calls = requested.getAllValues();
        assertThat(calls.getFirst()).contains(dead.getLinearSolveHandle());
        for (List<String> later : calls.subList(1, calls.size())) {
            assertThat(later)
                    .as("stalled 판정 뒤에는 요청 명단에서 빠져야 미확인 조회가 반복되지 않는다")
                    .doesNotContain(dead.getLinearSolveHandle());
        }
    }

    @Test
    @DisplayName("커서가 밀려 있으면 구간을 1일 이하로 나눠 빈틈없이 이어 호출한다")
    void splitsBackloggedCursorIntoWindows() {
        Semester semester = currentSemester();
        OffsetDateTime cursor = OffsetDateTime.now().minusDays(3);
        memberWithCursor(semester, "a", cursor);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of()));

        scheduler.refreshScores();

        // 호출 횟수를 상수로 박지 않는다 — 배치의 now() 는 테스트가 커서를 만든 시각보다 뒤라
        // 3일 구간이 "3일 + 약간" 이 되어 마지막 잔여 구간이 하나 더 생긴다. 고정할 성질은
        // 개수가 아니라 "각 구간이 1일 이하이고 빈틈 없이 이어진다" 이다.
        ArgumentCaptor<OffsetDateTime> from = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> to = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(linearSolvePartnerService, org.mockito.Mockito.atLeast(3))
                .fetchSolvedStats(anyList(), from.capture(), to.capture());

        List<OffsetDateTime> froms = from.getAllValues();
        List<OffsetDateTime> tos = to.getAllValues();
        assertThat(froms.getFirst()).as("첫 구간은 커서에서 시작한다").isEqualTo(cursor);
        for (int i = 0; i < froms.size(); i++) {
            assertThat(Duration.between(froms.get(i), tos.get(i)))
                    .as("1일을 넘으면 가드가 422 를 던진다")
                    .isLessThanOrEqualTo(Duration.ofDays(1));
            if (i > 0) {
                assertThat(froms.get(i))
                        .as("앞 구간의 to 와 다음 구간의 from 이 맞물려야 빠지는 시간이 없다")
                        .isEqualTo(tos.get(i - 1));
            }
        }
    }

    @Test
    @DisplayName("커서가 null 이면 학기 시작부터 — 7일 상한이 걸려 7구간이 된다")
    void nullCursorIsCappedAtBackfillLimit() {
        Semester semester = currentSemester(); // 2025-03-01 시작이라 7일 상한에 걸린다
        memberWithCursor(semester, "a", null);
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of()));

        scheduler.refreshScores();

        verify(linearSolvePartnerService, org.mockito.Mockito.times(RatingCursorWindow.MAX_BACKFILL_DAYS))
                .fetchSolvedStats(anyList(), any(), any());
    }

    @Test
    @DisplayName("refreshRatings 는 티어를 먼저, 점수를 나중에 돌린다")
    void refreshRatingsRunsTierBeforeScores() {
        Semester semester = currentSemester();
        Member member = memberWithCursor(semester, "a", OffsetDateTime.now().minusMinutes(15));
        when(linearSolvePartnerService.fetchTiers(anyList()))
                .thenReturn(List.of(response(member.getLinearSolveHandle(), Tier.PLATINUM_5)));
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of()));

        scheduler.refreshRatings();

        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(linearSolvePartnerService);
        inOrder.verify(linearSolvePartnerService).fetchTiers(anyList());
        inOrder.verify(linearSolvePartnerService).fetchSolvedStats(anyList(), any(), any());
        assertThat(ratingV2Repository.findByMember(member).orElseThrow().getTier())
                .as("점수가 먼저 돌면 아직 UNRATED 인 티어로 시즌 디비전이 굳는다")
                .isEqualTo(Tier.PLATINUM_5);
    }

    @Test
    @DisplayName("resetDailyStatus 는 rating_v2 의 일일 점수를 벌크로 초기화한다")
    void resetDailyStatusClearsDailyScore() {
        Member member = memberRepository.save(MemberFixture.regularNamed("daily"));
        RatingV2 rating = RatingV2.createFor(member);
        rating.increaseScore(50);
        ratingV2Repository.save(rating);
        em.flush();

        scheduler.resetDailyStatus();
        em.clear();

        RatingV2 reloaded = ratingV2Repository.findByMember(member).orElseThrow();
        assertThat(reloaded.getDailyScore())
                .as("이 크론이 없으면 일일 점수가 리셋되지 않아 스트릭 판정이 무너진다")
                .isZero();
        assertThat(reloaded.getTotalScore()).as("총점은 건드리지 않는다").isEqualTo(50);
    }

    @Test
    @DisplayName("티어 갱신이 실패해도 점수 배치는 돈다")
    void scoreBatchRunsEvenIfTierBatchFails() {
        Semester semester = currentSemester();
        memberWithCursor(semester, "a", OffsetDateTime.now().minusMinutes(15));
        when(linearSolvePartnerService.fetchTiers(anyList())).thenThrow(new IllegalStateException("boom"));
        when(linearSolvePartnerService.fetchSolvedStats(anyList(), any(), any()))
                .thenReturn(new SolvedStatsResult(Map.of(), List.of()));

        scheduler.refreshRatings();

        verify(linearSolvePartnerService).fetchSolvedStats(anyList(), any(), any());
    }
}
