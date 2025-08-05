package com.hiarc.hiarc.domain.member.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.semester.domain.QSemesterMember.semesterMember;

import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MemberRepositoryImpl implements MemberRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<MemberSearchResponse> search(MemberSearchRequest request, Pageable pageable) {
        // where 절은 BooleanBuilder 대신 where 다중 파라미터 방식으로 더 깔끔하게 작성 가능 (선택사항)

        // 2. select 절에서 Projections.constructor를 사용해 DTO로 직접 조회
        List<MemberSearchResponse> content = queryFactory
                .select(Projections.constructor(
                        MemberSearchResponse.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        member.studentId,
                        semesterMember.semester.id, // DTO에 맞게 학기 ID 전달
                        member.absenceStatus,
                        member.phoneAddress,
                        member.email))
                .from(member)
                .leftJoin(member.semesterMembers, semesterMember)
                .where(
                        // 동적 쿼리 조건들...
                        )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(member.countDistinct())
                .from(member)
                .leftJoin(member.semesterMembers, semesterMember)
                .where(
                        // 동적 쿼리 조건들...
                        );

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }
}
