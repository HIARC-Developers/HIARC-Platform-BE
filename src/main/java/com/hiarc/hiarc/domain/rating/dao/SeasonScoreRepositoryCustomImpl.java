package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.rating.domain.QRating.rating;
import static com.hiarc.hiarc.domain.rating.domain.QSeasonScore.seasonScore;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingSeasonScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;

@RequiredArgsConstructor
public class SeasonScoreRepositoryCustomImpl implements SeasonScoreRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<RatingScoreRankingResponse> findRankingBySeason(Season season, Division division, Pageable pageable) {
        List<RatingSeasonScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingSeasonScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score))
                .from(seasonScore)
                .join(seasonScore.rating, rating)
                .join(member)
                .on(member.rating.eq(rating))
                .where(seasonScore.season.eq(season), eqDivision(division))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(seasonScore.score.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery =
                queryFactory.select(seasonScore.count()).from(seasonScore).where(seasonScore.season.eq(season));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public List<RatingScoreRankingResponse> findRankingBySeason(Season season, Division division) {
        List<RatingSeasonScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingSeasonScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score))
                .from(seasonScore)
                .join(seasonScore.rating, rating)
                .join(member)
                .on(member.rating.eq(rating))
                .where(seasonScore.season.eq(season), eqDivision(division))
                .orderBy(seasonScore.score.desc())
                .fetch();

        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season) {
        List<RatingSeasonScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingSeasonScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score))
                .from(seasonScore)
                .join(seasonScore.rating, rating)
                .join(member)
                .on(member.rating.eq(rating))
                .where(seasonScore.season.eq(season), seasonScore.division.eq(division))
                .orderBy(seasonScore.score.desc())
                .fetch();

        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySeason(
            Division division, Season season, Pageable pageable) {
        List<RatingSeasonScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingSeasonScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score))
                .from(seasonScore)
                .join(seasonScore.rating, rating)
                .join(member)
                .on(member.rating.eq(rating))
                .where(seasonScore.season.eq(season), seasonScore.division.eq(division))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(seasonScore.score.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery =
                queryFactory.select(seasonScore.count()).from(seasonScore).where(seasonScore.season.eq(season));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression eqDivision(Division division) {
        return division != null ? seasonScore.division.eq(division) : null;
    }
}
