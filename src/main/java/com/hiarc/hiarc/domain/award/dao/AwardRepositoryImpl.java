package com.hiarc.hiarc.domain.award.dao;

import static com.hiarc.hiarc.domain.award.domain.QAward.award;
import static com.hiarc.hiarc.domain.member.domain.QMember.member;

import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.querydsl.core.types.Order;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.util.StringUtils;

@RequiredArgsConstructor
public class AwardRepositoryImpl implements AwardRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<AwardResponse> search(AwardSearchRequest request, Pageable pageable, Semester semester) {
        // content 조회
        List<AwardResponse> content = queryFactory
                .select(Projections.constructor(
                        AwardResponse.class,
                        award.id,
                        award.member.id,
                        award.studentName,
                        member.bojHandle,
                        award.organization,
                        award.name,
                        award.awardDetail,
                        award.awardDate,
                        award.isOfficial))
                .from(award)
                .join(award.member, member)
                .where(
                        organizationContains(request.organization()),
                        awardNameContains(request.awardName()),
                        memberNameOrHandleContains(request.memberNameHandle()),
                        awardDateInSemester(semester),
                        isOfficialEq(request.isOfficial()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(award.awardDate.asc())
                .fetch();

        // count 쿼리도 동일하게 수정합니다.
        JPAQuery<Long> countQuery = queryFactory
                .select(award.count())
                .from(award)
                .join(award.member, member)
                .where(
                        organizationContains(request.organization()),
                        awardNameContains(request.awardName()),
                        memberNameOrHandleContains(request.memberNameHandle()),
                        awardDateInSemester(semester),
                        isOfficialEq(request.isOfficial()));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression organizationContains(String organization) {
        return StringUtils.hasText(organization) ? award.organization.contains(organization) : null;
    }

    private BooleanExpression awardNameContains(String awardName) {
        return StringUtils.hasText(awardName) ? award.name.contains(awardName) : null;
    }

    private BooleanExpression memberNameOrHandleContains(String memberNameHandle) {
        BooleanExpression studentExpr = studentNameContains(memberNameHandle);
        BooleanExpression handleExpr = handleContains(memberNameHandle);

        if (studentExpr == null) return handleExpr;
        if (handleExpr == null) return studentExpr;
        return studentExpr.or(handleExpr);
    }

    private BooleanExpression studentNameContains(String name) {
        return StringUtils.hasText(name) ? award.studentName.contains(name) : null;
    }

    private BooleanExpression handleContains(String handle) {
        return StringUtils.hasText(handle) ? member.bojHandle.contains(handle) : null;
    }

    private BooleanExpression awardDateInSemester(Semester semester) {
        if (semester == null) {
            return null;
        }
        return award.awardDate.between(semester.getStartDate(), semester.getEndDate());
    }

    private BooleanExpression isOfficialEq(Boolean isOfficial) {
        return isOfficial != null ? award.isOfficial.eq(isOfficial) : null;
    }

    private OrderSpecifier<?>[] toOrderSpecifiers(Pageable pageable) {
        return pageable.getSort().stream()
                .map(order -> {
                    PathBuilder<?> path = new PathBuilder<>(award.getType(), award.getMetadata());
                    return new OrderSpecifier(
                            order.isAscending() ? Order.ASC : Order.DESC, path.get(order.getProperty()));
                })
                .toArray(OrderSpecifier[]::new);
    }
}
