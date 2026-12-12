package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.rating.domain.QRatingV2.ratingV2;
import static com.hiarc.hiarc.domain.rating.domain.QSeasonScoreV2.seasonScoreV2;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.QLegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingSeasonScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.QLegacySemesterMember;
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
 * 시즌 디비전 랭킹 — v2.
 *
 * <p><b>구 {@link SeasonScoreRepositoryCustomImpl} 과의 차이는 조인 형태다.</b> 구 빌더는 이렇게 생겼었다.
 *
 * <pre>{@code
 * .from(seasonScore)
 * .join(seasonScore.rating, rating)
 * .join(member).on(member.rating.eq(rating))                     // FK 역방향 theta join
 * .join(semesterMember).on(
 *         member.memberRole.in(REGULAR, ADMIN),
 *         semesterMember.member.eq(member),                      // theta join
 *         semesterMember.semester.eq(season.getSemester()),
 *         semesterMember.applicationStatus.eq(APPROVED))
 * }</pre>
 *
 * <p>점수가 {@code Rating} 을 참조하고 {@code Member} 가 FK 를 갖는 구조라, "이 점수의 회원이 그 학기에 승인된 학회원인가" 를 확인하려면
 * 두 번의 theta join 을 거쳐야 했다. v2 는 점수가 {@code SemesterMember} 를 직접 참조하고 {@code RatingV2} 가 {@code member_id}
 * 를 소유하므로 전부 경로 조인이 된다.
 *
 * <p><b>{@code semesterMember.semester} 조건이 사라진 이유</b>도 같다. FK 가 이미 <b>그 학기의</b> {@code SemesterMember} 를
 * 가리키고, {@code (season_id, semester_member_id)} 유니크 인덱스가 한 시즌당 한 행을 보장한다. 학기 일치를 따로 확인할 필요가 없다.
 */
@RequiredArgsConstructor
public class SeasonScoreV2RepositoryCustomImpl implements SeasonScoreV2RepositoryCustom {

    private final JPAQueryFactory queryFactory;

    // 레이팅 v2 는 구 회원·구 학회원에 묶여 있다. #197 이 새 레이팅으로 옮길 때까지 랭킹은 이 기록을 그대로 보여 준다.
    private static final QLegacyMember member = QLegacyMember.legacyMember;
    private static final QLegacySemesterMember semesterMember = QLegacySemesterMember.legacySemesterMember;

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season) {
        List<RatingSeasonScoreRankingDto> dtos = rankingQuery(division, season)
                .orderBy(seasonScoreV2.score.desc())
                .fetch();

        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySeason(
            Division division, Season season, Pageable pageable) {
        List<RatingSeasonScoreRankingDto> dtos = rankingQuery(division, season)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(seasonScoreV2.score.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery = queryFactory
                .select(seasonScoreV2.count())
                .from(seasonScoreV2)
                .join(seasonScoreV2.semesterMember, semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV2)
                .on(ratingV2.member.eq(member))
                .where(rankingConditions(division, season));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    /** 목록·페이지가 같은 조인·조건을 쓰도록 한곳에 모은다 — 구 코드는 세 빌더에 같은 절을 세 번 적어 두고 있었다. */
    private JPAQuery<RatingSeasonScoreRankingDto> rankingQuery(Division division, Season season) {
        return queryFactory
                .select(Projections.constructor(
                        RatingSeasonScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.handle,
                        ratingV2.tier,
                        ratingV2.totalScore,
                        ratingV2.dailyScore,
                        seasonScoreV2.score))
                .from(seasonScoreV2)
                .join(seasonScoreV2.semesterMember, semesterMember)
                .join(semesterMember.member, member)
                .join(ratingV2)
                .on(ratingV2.member.eq(member))
                .where(rankingConditions(division, season));
    }

    private BooleanExpression[] rankingConditions(Division division, Season season) {
        return new BooleanExpression[] {
            seasonScoreV2.season.eq(season),
            member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
            semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED),
            eqDivision(division)
        };
    }

    /** {@code null} 이면 조건을 걸지 않는다 — QueryDSL 의 {@code where} 는 null 인자를 무시한다. */
    private BooleanExpression eqDivision(Division division) {
        return division != null ? seasonScoreV2.division.eq(division) : null;
    }
}
