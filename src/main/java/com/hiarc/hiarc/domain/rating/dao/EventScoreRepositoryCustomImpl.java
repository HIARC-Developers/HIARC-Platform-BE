package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.rating.domain.QEventScore.eventScore;
import static com.hiarc.hiarc.domain.rating.domain.QRating.rating;

import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;

@RequiredArgsConstructor
public class EventScoreRepositoryCustomImpl implements EventScoreRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<RatingScoreRankingResponse> findRankingByEvent(Event event, Pageable pageable) {
        List<RatingScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        null,
                        eventScore.score))
                .from(eventScore)
                .join(eventScore.rating, rating)
                .join(member)
                .on(member.rating.eq(rating))
                .where(eventScore.event.eq(event))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(eventScore.score.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery =
                queryFactory.select(eventScore.count()).from(eventScore).where(eventScore.event.eq(event));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }
}
