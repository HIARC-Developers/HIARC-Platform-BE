package com.hiarc.hiarc.domain.award.dao;

import static com.hiarc.hiarc.domain.award.domain.QAward.award;
import static com.hiarc.hiarc.domain.member.domain.QLegacyMember.legacyMember;
import static com.hiarc.hiarc.domain.member.domain.QMemberV3.memberV3;

import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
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

    /**
     * 수상 목록. 전환 전 수상은 새 회원이 없어 두 회원 참조를 모두 LEFT JOIN 하고, 핸들은 새 회원 것을 먼저 쓴다. 전환 전 수상의 {@code memberId} 는
     * {@code null} 이다.
     */
    @Override
    public Page<AwardResponse> search(AwardSearchRequest request, Pageable pageable, Semester semester) {
        // content 조회
        List<AwardResponse> content = queryFactory
                .select(Projections.constructor(
                        AwardResponse.class,
                        award.id,
                        memberV3.id,
                        award.studentName,
                        memberV3.handle.coalesce(legacyMember.handle),
                        award.organization,
                        award.name,
                        award.awardDetail,
                        award.awardDate,
                        award.isOfficial))
                .from(award)
                .leftJoin(award.member, memberV3)
                .leftJoin(award.legacyMember, legacyMember)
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

        // count 도 content 와 같은 조인을 쓴다. 핸들 검색 조건이 두 회원 참조를 함께 보기 때문이다.
        JPAQuery<Long> countQuery = queryFactory
                .select(award.count())
                .from(award)
                .leftJoin(award.member, memberV3)
                .leftJoin(award.legacyMember, legacyMember)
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
        return StringUtils.hasText(handle)
                ? memberV3.handle.coalesce(legacyMember.handle).contains(handle)
                : null;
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
}
