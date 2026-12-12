package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.rating.domain.QRatingV3.ratingV3;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.QMemberV3;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingStreakRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingStreakRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.QSemesterMemberV3;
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

/**
 * 학기 단위 레이팅 랭킹.
 *
 * <p>{@code semesterMember} 를 루트로 회원과 레이팅을 경로 조인한다. 승인된 정회원·관리자만 나오고, 레이팅이 아직 없는 학회원(첫 갱신 전)은
 * 빠진다.
 */
@RequiredArgsConstructor
public class RatingV3RepositoryCustomImpl implements RatingV3RepositoryCustom {

    private final JPAQueryFactory queryFactory;

    private static final QMemberV3 member = QMemberV3.memberV3;
    private static final QSemesterMemberV3 semesterMember = QSemesterMemberV3.semesterMemberV3;

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySemester(Division division, Semester semester) {
        return toResponses(scoreRankingQuery(division, semester)
                .orderBy(ratingV3.totalScore.desc())
                .fetch());
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySemester(
            Division division, Semester semester, Pageable pageable) {
        List<RatingScoreRankingResponse> content = toResponses(scoreRankingQuery(division, semester)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(ratingV3.totalScore.desc())
                .fetch());

        JPAQuery<Long> countQuery =
                joinGraph(queryFactory.select(semesterMember.count())).where(conditions(semester, division));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public Page<RatingStreakRankingResponse> findStreakRankingBySemester(
            Semester semester, Pageable pageable, Season season) {
        List<RatingStreakRankingDto> dtos = joinGraph(queryFactory.select(Projections.constructor(
                        RatingStreakRankingDto.class,
                        member.id,
                        member.name,
                        member.handle,
                        ratingV3.tier,
                        ratingV3.division,
                        ratingV3.streak)))
                .where(conditions(semester, null))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(ratingV3.streak.currentStreak.desc())
                .fetch();

        List<RatingStreakRankingResponse> content = dtos.stream()
                .map(dto -> RatingStreakRankingResponse.of(dto, season))
                .toList();

        // 카운트도 본문과 같은 조인 그래프를 쓴다. 레이팅이 없는 학회원까지 세면 두 값이 어긋난다.
        JPAQuery<Long> countQuery =
                joinGraph(queryFactory.select(semesterMember.count())).where(conditions(semester, null));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public List<RatingV3> findAllBySemesterAndDivision(Semester semester, Division division) {
        return joinGraph(queryFactory.select(ratingV3))
                .where(conditions(semester, division))
                .fetch();
    }

    private JPAQuery<RatingScoreRankingDto> scoreRankingQuery(Division division, Semester semester) {
        return joinGraph(queryFactory.select(Projections.constructor(
                        RatingScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.handle,
                        ratingV3.tier,
                        ratingV3.totalScore,
                        ratingV3.dailyScore)))
                .where(conditions(semester, division));
    }

    private <T> JPAQuery<T> joinGraph(JPAQuery<T> query) {
        return query.from(semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV3)
                .on(ratingV3.member.eq(member));
    }

    private BooleanExpression[] conditions(Semester semester, Division division) {
        return new BooleanExpression[] {
            member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
            semesterMember.semester.eq(semester),
            semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
            eqDivision(division)
        };
    }

    private List<RatingScoreRankingResponse> toResponses(List<RatingScoreRankingDto> dtos) {
        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    private BooleanExpression eqDivision(Division division) {
        return division != null ? ratingV3.division.eq(division) : null;
    }
}
