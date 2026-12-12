package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.rating.domain.QRatingV3.ratingV3;
import static com.hiarc.hiarc.domain.rating.domain.QSeasonScoreV3.seasonScoreV3;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.QMemberV3;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingSeasonScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.QSemesterMemberV3;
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
 * 시즌 디비전 랭킹.
 *
 * <p>점수가 학기 학회원({@code semester_member_v3})을 직접 참조하므로 전부 경로 조인이다. 학기 조건을 따로 걸지 않는 이유도 같다. FK 가 이미
 * <b>그 학기의</b> 학회원을 가리키고, {@code (season_id, semester_member_v3_id)} 유니크가 한 시즌당 한 행을 보장한다.
 */
@RequiredArgsConstructor
public class SeasonScoreV3RepositoryCustomImpl implements SeasonScoreV3RepositoryCustom {

    private final JPAQueryFactory queryFactory;

    private static final QMemberV3 member = QMemberV3.memberV3;
    private static final QSemesterMemberV3 semesterMember = QSemesterMemberV3.semesterMemberV3;

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season) {
        List<RatingSeasonScoreRankingDto> dtos = rankingQuery(division, season)
                .orderBy(seasonScoreV3.score.desc())
                .fetch();

        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySeason(
            Division division, Season season, Pageable pageable) {
        List<RatingSeasonScoreRankingDto> dtos = rankingQuery(division, season)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(seasonScoreV3.score.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery = queryFactory
                .select(seasonScoreV3.count())
                .from(seasonScoreV3)
                .join(seasonScoreV3.semesterMember, semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV3)
                .on(ratingV3.member.eq(member))
                .where(rankingConditions(division, season));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    /** 목록·페이지가 같은 조인·조건을 쓰도록 한곳에 모은다. */
    private JPAQuery<RatingSeasonScoreRankingDto> rankingQuery(Division division, Season season) {
        return queryFactory
                .select(Projections.constructor(
                        RatingSeasonScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.handle,
                        ratingV3.tier,
                        ratingV3.totalScore,
                        ratingV3.dailyScore,
                        seasonScoreV3.score))
                .from(seasonScoreV3)
                .join(seasonScoreV3.semesterMember, semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV3)
                .on(ratingV3.member.eq(member))
                .where(rankingConditions(division, season));
    }

    private BooleanExpression[] rankingConditions(Division division, Season season) {
        return new BooleanExpression[] {
            seasonScoreV3.season.eq(season),
            member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
            semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
            eqDivision(division)
        };
    }

    /** {@code null} 이면 조건을 걸지 않는다 — QueryDSL 의 {@code where} 는 null 인자를 무시한다. */
    private BooleanExpression eqDivision(Division division) {
        return division != null ? seasonScoreV3.division.eq(division) : null;
    }
}
