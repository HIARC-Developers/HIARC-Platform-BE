package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.rating.domain.QEventScoreV3.eventScoreV3;
import static com.hiarc.hiarc.domain.rating.domain.QRatingV3.ratingV3;
import static com.hiarc.hiarc.domain.rating.domain.QSeasonScoreV3.seasonScoreV3;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.QMemberV3;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingEventScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.QSemesterMemberV3;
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
 * 이벤트 랭킹.
 *
 * <p>{@code eventScoreV3} 를 루트로 {@code semesterMember → member → ratingV3} 를 경로로 타고 내려간다. {@code seasonScoreV3} 만
 * ON 절로 붙는다. 시즌 점수와 이벤트 점수는 둘 다 학회원에 매달린 형제라 한쪽에서 다른 쪽으로 가는 경로가 없다.
 *
 * <p><b>시즌 점수 조인은 INNER 다.</b> 시즌 점수가 없는 회원은 이벤트 랭킹에도 나오지 않는다. v2 와 같다.
 *
 * <p><b>정렬 키가 메서드마다 다르다.</b> {@link #findRankingByEvent} 는 이벤트 점수, {@link
 * #findDivisionRankingBySeasonAndEvent} 는 <b>시즌 점수</b> 내림차순이다. v2 동작을 그대로 옮겼다. 디비전 랭킹을 시즌 점수로 정렬하는
 * 것이 의도인지는 확인되지 않았다.
 */
@RequiredArgsConstructor
public class EventScoreV3RepositoryCustomImpl implements EventScoreV3RepositoryCustom {

    private final JPAQueryFactory queryFactory;

    private static final QMemberV3 member = QMemberV3.memberV3;
    private static final QSemesterMemberV3 semesterMember = QSemesterMemberV3.semesterMemberV3;

    @Override
    public Page<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event, Pageable pageable) {
        return page(null, season, event, pageable, eventScoreV3.score.desc());
    }

    @Override
    public List<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event) {
        return toResponses(rankingQuery(null, season, event)
                .orderBy(eventScoreV3.score.desc())
                .fetch());
    }

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event) {
        // 정렬 키가 시즌 점수인 것은 v2 동작 그대로다. 클래스 javadoc 참고.
        return toResponses(rankingQuery(division, season, event)
                .orderBy(seasonScoreV3.score.desc())
                .fetch());
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event, Pageable pageable) {
        return page(division, season, event, pageable, seasonScoreV3.score.desc());
    }

    private Page<RatingScoreRankingResponse> page(
            Division division, Season season, Event event, Pageable pageable, OrderSpecifier<Integer> orderBy) {

        List<RatingScoreRankingResponse> content = toResponses(rankingQuery(division, season, event)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(orderBy)
                .fetch());

        JPAQuery<Long> countQuery =
                joinGraph(queryFactory.select(eventScoreV3.count()), season).where(rankingConditions(division, event));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private JPAQuery<RatingEventScoreRankingDto> rankingQuery(Division division, Season season, Event event) {
        JPAQuery<RatingEventScoreRankingDto> select = queryFactory.select(Projections.constructor(
                RatingEventScoreRankingDto.class,
                member.id,
                member.name,
                member.handle,
                ratingV3.tier,
                ratingV3.totalScore,
                ratingV3.dailyScore,
                seasonScoreV3.score,
                eventScoreV3.score));

        return joinGraph(select, season).where(rankingConditions(division, event));
    }

    /** 여섯 개 빌더가 같은 조인 그래프를 쓰도록 한곳에 모은다. */
    private <T> JPAQuery<T> joinGraph(JPAQuery<T> query, Season season) {
        return query.from(eventScoreV3)
                .join(eventScoreV3.semesterMember, semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV3)
                .on(ratingV3.member.eq(member))
                .join(seasonScoreV3)
                .on(seasonScoreV3.semesterMember.eq(semesterMember).and(seasonScoreV3.season.eq(season)));
    }

    private BooleanExpression[] rankingConditions(Division division, Event event) {
        return new BooleanExpression[] {
            eventScoreV3.event.eq(event),
            member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
            semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
            eqDivision(division)
        };
    }

    private List<RatingScoreRankingResponse> toResponses(List<RatingEventScoreRankingDto> dtos) {
        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    /** 디비전은 <b>시즌 점수</b>의 스냅샷을 본다. 이벤트 점수에는 디비전이 없다. */
    private BooleanExpression eqDivision(Division division) {
        return division != null ? seasonScoreV3.division.eq(division) : null;
    }
}
