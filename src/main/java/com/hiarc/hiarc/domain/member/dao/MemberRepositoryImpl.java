package com.hiarc.hiarc.domain.member.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.semester.domain.QSemesterMember.semesterMember;

import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQuery;
import java.util.List;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.util.StringUtils;

@Repository
@RequiredArgsConstructor
public class MemberRepositoryImpl implements MemberRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<MemberSearchResponse> search(MemberSearchRequest request, Pageable pageable) {
        BooleanBuilder builder = new BooleanBuilder();

        if (StringUtils.hasText(request.getName())) {
            builder.and(member.name.contains(request.getName()));
        }
        if (StringUtils.hasText(request.getBojHandle())) {
            builder.and(member.bojHandle.contains(request.getBojHandle()));
        }
        if (request.getSemester() != null) {
            builder.and(semesterMember.semester.id.eq(request.getSemester()));
        }
        if (request.getAbsenceStatus() != null) {
            builder.and(member.absenceStatus.eq(request.getAbsenceStatus()));
        }

        List<MemberSearchResponse> content = queryFactory
                .select(Projections.constructor(
                        MemberSearchResponse.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        member.studentId,
                        semesterMember.semester.id,
                        member.absenceStatus,
                        member.phoneAddress,
                        member.email))
                .from(member)
                .leftJoin(member.semesterMembers, semesterMember)
                .where(builder)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(member.count())
                .from(member)
                .leftJoin(member.semesterMembers, semesterMember)
                .where(builder);

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }
}
