package com.hiarc.hiarc.domain.award.dao;

import static com.hiarc.hiarc.domain.award.domain.QAward.award;
import static com.hiarc.hiarc.domain.member.domain.QMember.member;

import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardSearchResponse;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQuery;
import java.util.List;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.util.StringUtils;

@Repository
@RequiredArgsConstructor
public class AwardRepositoryImpl implements AwardRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<AwardSearchResponse> search(AwardSearchRequest request, Pageable pageable) {
        BooleanBuilder builder = new BooleanBuilder();

        if (StringUtils.hasText(request.getHost())) {
            builder.and(award.host.contains(request.getHost()));
        }
        if (StringUtils.hasText(request.getCompetition())) {
            builder.and(award.competition.contains(request.getCompetition()));
        }
        if (StringUtils.hasText(request.getName())) {
            builder.and(member.name.contains(request.getName()));
        }

        List<AwardSearchResponse> content = queryFactory
                .select(Projections.constructor(
                        AwardSearchResponse.class, award.id, award.host, award.competition, member.name, award.prize))
                .from(award)
                .join(award.member, member)
                .where(builder)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(award.count())
                .from(award)
                .join(award.member, member)
                .where(builder);

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }
}
