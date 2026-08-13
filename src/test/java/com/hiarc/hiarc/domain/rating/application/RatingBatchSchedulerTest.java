package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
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
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
}
