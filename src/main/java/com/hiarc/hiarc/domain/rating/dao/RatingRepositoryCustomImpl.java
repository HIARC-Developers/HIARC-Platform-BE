package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.rating.domain.QRating.rating;
import static com.hiarc.hiarc.domain.semester.domain.QSemesterMember.semesterMember;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingStreakRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingStreakRankingResponse;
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

@RequiredArgsConstructor
public class RatingRepositoryCustomImpl implements RatingRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySemester(Division division, Semester semester) {
        List<RatingScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.linearSolveHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore))
                .from(semesterMember)
                .join(semesterMember.member, member)
                .join(member.rating, rating)
                .where(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.semester.eq(semester),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
                        eqDivision(division))
                .orderBy(rating.totalScore.desc())
                .fetch();

        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySemester(
            Division division, Semester semester, Pageable pageable) {
        List<RatingScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.linearSolveHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore))
                .from(semesterMember)
                .join(semesterMember.member, member)
                .join(member.rating, rating)
                .where(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.semester.eq(semester),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
                        eqDivision(division))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(rating.totalScore.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery = queryFactory
                .select(semesterMember.count())
                .from(semesterMember)
                .join(semesterMember.member, member)
                .join(member.rating, rating)
                .where(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.semester.eq(semester),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
                        eqDivision(division));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public Page<RatingStreakRankingResponse> findStreakRankingBySemester(
            Semester semester, Pageable pageable, Season season) {
        List<RatingStreakRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingStreakRankingDto.class,
                        member.id,
                        member.name,
                        member.linearSolveHandle,
                        rating.tier,
                        rating.division,
                        rating.streak))
                .from(semesterMember)
                .join(semesterMember.member, member)
                .join(member.rating, rating)
                .where(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.semester.eq(semester),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(rating.streak.currentStreak.desc())
                .fetch();

        List<RatingStreakRankingResponse> content = dtos.stream()
                .map(dto -> RatingStreakRankingResponse.of(dto, season))
                .toList();

        JPAQuery<Long> countQuery = queryFactory
                .select(semesterMember.count())
                .from(semesterMember)
                .join(semesterMember.member, member)
                .where(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.semester.eq(semester),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression eqDivision(Division division) {
        return division != null ? rating.division.eq(division) : null;
    }
}
