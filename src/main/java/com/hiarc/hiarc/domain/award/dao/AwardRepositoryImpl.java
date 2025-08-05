package com.hiarc.hiarc.domain.award.dao;

import static com.hiarc.hiarc.domain.award.domain.QAward.award;
import static com.hiarc.hiarc.domain.member.domain.QMember.member;

import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardSearchResponse;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
@RequiredArgsConstructor
public class AwardRepositoryImpl implements AwardRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<AwardSearchResponse> search(AwardSearchRequest request, Pageable pageable) {
        List<AwardSearchResponse> content = queryFactory
                .select(Projections.constructor(
                        AwardSearchResponse.class,
                        award.id,
                        award.organizer,
                        award.competitionName,
                        member.name,
                        award.prize,
                        award.awardDetail,
                        award.competitionDate,
                        award.adminHandle,
                        award.awardStatus,
                        award.awardType))
                .from(award)
                .join(award.member, member)
                .where(
                        organizerContains(request.getOrganizer()),
                        competitionNameContains(request.getCompetitionName()),
                        nameContains(request.getName()),
                        competitionDateEq(request.getCompetitionDate()),
                        adminHandleContains(request.getAdminHandle()),
                        awardStatusEq(request.getAwardStatus()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(award.count())
                .from(award)
                .join(award.member, member)
                .where(
                        organizerContains(request.getOrganizer()),
                        competitionNameContains(request.getCompetitionName()),
                        nameContains(request.getName()),
                        competitionDateEq(request.getCompetitionDate()),
                        adminHandleContains(request.getAdminHandle()),
                        awardStatusEq(request.getAwardStatus()));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression organizerContains(String organizer) {
        return StringUtils.hasText(organizer) ? award.organizer.contains(organizer) : null;
    }

    private BooleanExpression competitionNameContains(String competitionName) {
        return StringUtils.hasText(competitionName) ? award.competitionName.contains(competitionName) : null;
    }

    private BooleanExpression nameContains(String name) {
        return StringUtils.hasText(name) ? member.name.contains(name) : null;
    }

    private BooleanExpression competitionDateEq(java.time.LocalDate competitionDate) {
        return competitionDate != null ? award.competitionDate.eq(competitionDate) : null;
    }

    private BooleanExpression adminHandleContains(String adminHandle) {
        return StringUtils.hasText(adminHandle) ? award.adminHandle.contains(adminHandle) : null;
    }

    private BooleanExpression awardStatusEq(com.hiarc.hiarc.domain.award.domain.AwardStatus awardStatus) {
        return awardStatus != null ? award.awardStatus.eq(awardStatus) : null;
    }
}
