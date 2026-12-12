package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.rating.domain.QEventScoreV2.eventScoreV2;
import static com.hiarc.hiarc.domain.rating.domain.QRatingV2.ratingV2;
import static com.hiarc.hiarc.domain.rating.domain.QSeasonScoreV2.seasonScoreV2;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.QLegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingEventScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.QLegacySemesterMember;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * 이벤트 랭킹 — v2.
 *
 * <p><b>조인 형태.</b> 구 {@link EventScoreRepositoryCustomImpl} 은 {@code rating} 을 루트로 두고 네 개의 ON 절로 나머지를
 * 엮었다 — {@code seasonScore.rating.eq(rating)}, {@code eventScore.rating.eq(rating)},
 * {@code member.rating.eq(rating)}(FK 역방향), {@code semesterMember.member.eq(member)}. v2 는
 * {@code eventScoreV2} 를 루트로 {@code semesterMember → member → ratingV2} 를 경로로 타고 내려간다.
 *
 * <p>{@code seasonScoreV2} 만 ON 절이 남는다. 시즌 점수와 이벤트 점수는 둘 다 {@code semesterMember} 에 매달린 <b>형제</b>라
 * 한쪽에서 다른 쪽으로 가는 경로가 없기 때문이다. 다만 이제는 FK 정방향({@code seasonScoreV2.semesterMember}) 비교이고, 구 코드처럼
 * 역방향 조인을 두 번 거치지 않는다.
 *
 * <p><b>시즌 점수 조인은 INNER 다</b> — 구 동작 그대로다. 시즌 점수가 없는 회원은 이벤트 랭킹에도 나오지 않는다.
 *
 * <p><b>정렬 키가 메서드마다 다르다.</b> {@link #findRankingByEvent} 는 이벤트 점수, {@link
 * #findDivisionRankingBySeasonAndEvent} 는 <b>시즌 점수</b> 내림차순이다(구 코드 {@code :147}, {@code :183}). 디비전
 * 랭킹인데 이벤트 점수가 아니라 시즌 점수로 정렬하는 것이 의도인지는 <b>확인되지 않았다</b>. 이번 전환의 범위는 조인 재작성이므로 동작을 그대로 옮기고 여기에
 * 남긴다 — 바꾸려면 별도 판단이 필요하다.
 */
@RequiredArgsConstructor
public class EventScoreV2RepositoryCustomImpl implements EventScoreV2RepositoryCustom {

    private final JPAQueryFactory queryFactory;

    // 레이팅 v2 는 구 회원·구 학회원에 묶여 있다. #197 이 새 레이팅으로 옮길 때까지 랭킹은 이 기록을 그대로 보여 준다.
    private static final QLegacyMember member = QLegacyMember.legacyMember;
    private static final QLegacySemesterMember semesterMember = QLegacySemesterMember.legacySemesterMember;

    @Override
    public Page<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event, Pageable pageable) {
        return page(null, season, event, pageable, eventScoreV2.score.desc());
    }

    @Override
    public List<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event) {
        return toResponses(rankingQuery(null, season, event)
                .orderBy(eventScoreV2.score.desc())
                .fetch());
    }

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event) {
        // 정렬 키가 시즌 점수인 것은 구 동작 유지다 — 클래스 javadoc 참고.
        return toResponses(rankingQuery(division, season, event)
                .orderBy(seasonScoreV2.score.desc())
                .fetch());
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event, Pageable pageable) {
        return page(division, season, event, pageable, seasonScoreV2.score.desc());
    }

    private Page<RatingScoreRankingResponse> page(
            Division division, Season season, Event event, Pageable pageable, OrderSpecifier<Integer> orderBy) {

        List<RatingScoreRankingResponse> content = toResponses(rankingQuery(division, season, event)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(orderBy)
                .fetch());

        JPAQuery<Long> countQuery =
                joinGraph(queryFactory.select(eventScoreV2.count()), season).where(rankingConditions(division, event));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private JPAQuery<RatingEventScoreRankingDto> rankingQuery(Division division, Season season, Event event) {
        JPAQuery<RatingEventScoreRankingDto> select = queryFactory.select(Projections.constructor(
                RatingEventScoreRankingDto.class,
                member.id,
                member.name,
                member.handle,
                ratingV2.tier,
                ratingV2.totalScore,
                ratingV2.dailyScore,
                seasonScoreV2.score,
                eventScoreV2.score));

        return joinGraph(select, season).where(rankingConditions(division, event));
    }

    /** 여섯 개 빌더가 같은 조인 그래프를 쓰도록 한곳에 모은다 — 구 코드는 이 절을 네 벌 복제해 두고 있었다. */
    private <T> JPAQuery<T> joinGraph(JPAQuery<T> query, Season season) {
        return query.from(eventScoreV2)
                .join(eventScoreV2.semesterMember, semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV2)
                .on(ratingV2.member.eq(member))
                .join(seasonScoreV2)
                .on(seasonScoreV2.semesterMember.eq(semesterMember).and(seasonScoreV2.season.eq(season)));
    }

    private BooleanExpression[] rankingConditions(Division division, Event event) {
        return new BooleanExpression[] {
            eventScoreV2.event.eq(event),
            member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
            semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
            eqDivision(division)
        };
    }

    private List<RatingScoreRankingResponse> toResponses(List<RatingEventScoreRankingDto> dtos) {
        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    /** 디비전은 <b>시즌 점수</b>의 스냅샷을 본다 — 구 코드와 같다. 이벤트 점수에는 디비전이 없다. */
    private BooleanExpression eqDivision(Division division) {
        return division != null ? seasonScoreV2.division.eq(division) : null;
    }
}
