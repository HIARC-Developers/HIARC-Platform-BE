package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.rating.domain.QRatingV2.ratingV2;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.QLegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingStreakRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingStreakRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.QLegacySemesterMember;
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
 * 학기 단위 레이팅 랭킹 — v2.
 *
 * <p>구 {@link RatingRepositoryCustomImpl} 은 이미 {@code semesterMember} 를 루트로 하는 경로 조인이었다. 바뀌는 것은
 * <b>어느 레이팅을 읽는가</b> 하나다 — {@code member.rating}(구) 에서 {@code member.ratingV2} 로.
 *
 * <p>이 전환이 필수인 이유는 데이터 신선도다. M2-3 이후 구 {@code rating} 에 점수를 쓰는 경로가 없어, 그대로 두면 시즌이 없는 기간의 랭킹과
 * 스트릭 랭킹이 <b>전환 시점에 멈춘 값</b>을 계속 보여 준다.
 */
@RequiredArgsConstructor
public class RatingV2RepositoryCustomImpl implements RatingV2RepositoryCustom {

    private final JPAQueryFactory queryFactory;

    // 레이팅 v2 는 구 회원·구 학회원에 묶여 있다. #197 이 새 레이팅으로 옮길 때까지 랭킹은 이 기록을 그대로 보여 준다.
    private static final QLegacyMember member = QLegacyMember.legacyMember;
    private static final QLegacySemesterMember semesterMember = QLegacySemesterMember.legacySemesterMember;

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySemester(Division division, Semester semester) {
        return toResponses(scoreRankingQuery(division, semester)
                .orderBy(ratingV2.totalScore.desc())
                .fetch());
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySemester(
            Division division, Semester semester, Pageable pageable) {
        List<RatingScoreRankingResponse> content = toResponses(scoreRankingQuery(division, semester)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(ratingV2.totalScore.desc())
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
                        ratingV2.tier,
                        ratingV2.division,
                        ratingV2.streak)))
                .where(conditions(semester, null))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(ratingV2.streak.currentStreak.desc())
                .fetch();

        List<RatingStreakRankingResponse> content = dtos.stream()
                .map(dto -> RatingStreakRankingResponse.of(dto, season))
                .toList();

        // 구 코드의 카운트 쿼리는 rating 을 조인하지 않았다. v2 는 조인 그래프를 공유해
        // 본문과 같은 모집단을 세도록 맞춘다 — 레이팅이 없는 회원이 있으면 두 값이 어긋난다.
        JPAQuery<Long> countQuery =
                joinGraph(queryFactory.select(semesterMember.count())).where(conditions(semester, null));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public List<RatingV2> findAllBySemesterAndDivision(Semester semester, Division division) {
        return joinGraph(queryFactory.select(ratingV2))
                .where(conditions(semester, division))
                .fetch();
    }

    private JPAQuery<RatingScoreRankingDto> scoreRankingQuery(Division division, Semester semester) {
        return joinGraph(queryFactory.select(Projections.constructor(
                        RatingScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.handle,
                        ratingV2.tier,
                        ratingV2.totalScore,
                        ratingV2.dailyScore)))
                .where(conditions(semester, division));
    }

    private <T> JPAQuery<T> joinGraph(JPAQuery<T> query) {
        return query.from(semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV2)
                .on(ratingV2.member.eq(member));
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
        return division != null ? ratingV2.division.eq(division) : null;
    }
}
