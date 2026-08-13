package com.hiarc.hiarc.domain.rating.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.rating.domain.QEventScore.eventScore;
import static com.hiarc.hiarc.domain.rating.domain.QRating.rating;
import static com.hiarc.hiarc.domain.rating.domain.QSeasonScore.seasonScore;
import static com.hiarc.hiarc.domain.semester.domain.QSemesterMember.semesterMember;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingEventScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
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
public class EventScoreRepositoryCustomImpl implements EventScoreRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event, Pageable pageable) {
        List<RatingEventScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingEventScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.linearSolveHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score,
                        eventScore.score))
                .from(rating)
                .join(seasonScore)
                .on(seasonScore.rating.eq(rating).and(seasonScore.season.eq(season)))
                .join(eventScore)
                .on(eventScore.rating.eq(rating).and(eventScore.event.eq(event)))
                .join(member)
                .on(member.rating.eq(rating))
                .join(semesterMember)
                .on(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.member.eq(member),
                        semesterMember.semester.eq(season.getSemester()),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED))
                .where(seasonScore.season.eq(season), eventScore.event.eq(event))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(eventScore.score.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery = queryFactory
                .select(rating.count())
                .from(rating)
                .join(seasonScore)
                .on(seasonScore.rating.eq(rating).and(seasonScore.season.eq(season)))
                .join(eventScore)
                .on(eventScore.rating.eq(rating).and(eventScore.event.eq(event)))
                .join(member)
                .on(member.rating.eq(rating))
                .join(semesterMember)
                .on(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.member.eq(member),
                        semesterMember.semester.eq(season.getSemester()),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED))
                .where(seasonScore.season.eq(season), eventScore.event.eq(event));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public List<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event) {
        List<RatingEventScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingEventScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.linearSolveHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score,
                        eventScore.score))
                .from(rating)
                .join(seasonScore)
                .on(seasonScore.rating.eq(rating).and(seasonScore.season.eq(season)))
                .join(eventScore)
                .on(eventScore.rating.eq(rating).and(eventScore.event.eq(event)))
                .join(member)
                .on(member.rating.eq(rating))
                .join(semesterMember)
                .on(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.member.eq(member),
                        semesterMember.semester.eq(season.getSemester()),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED))
                .where(seasonScore.season.eq(season), eventScore.event.eq(event))
                .orderBy(eventScore.score.desc())
                .fetch();

        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    @Override
    public List<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event) {
        List<RatingEventScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingEventScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.linearSolveHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score,
                        eventScore.score))
                .from(rating)
                .join(seasonScore)
                .on(seasonScore.rating.eq(rating).and(seasonScore.season.eq(season)))
                .join(eventScore)
                .on(eventScore.rating.eq(rating).and(eventScore.event.eq(event)))
                .join(member)
                .on(member.rating.eq(rating))
                .join(semesterMember)
                .on(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.member.eq(member),
                        semesterMember.semester.eq(season.getSemester()),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED))
                .where(seasonScore.season.eq(season), eventScore.event.eq(event), eqDivision(division))
                .orderBy(seasonScore.score.desc())
                .fetch();

        return dtos.stream().map(RatingScoreRankingResponse::from).toList();
    }

    @Override
    public Page<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event, Pageable pageable) {
        List<RatingEventScoreRankingDto> dtos = queryFactory
                .select(Projections.constructor(
                        RatingEventScoreRankingDto.class,
                        member.id,
                        member.name,
                        member.linearSolveHandle,
                        rating.tier,
                        rating.totalScore,
                        rating.dailyScore,
                        seasonScore.score,
                        eventScore.score))
                .from(rating)
                .join(seasonScore)
                .on(seasonScore.rating.eq(rating).and(seasonScore.season.eq(season)))
                .join(eventScore)
                .on(eventScore.rating.eq(rating).and(eventScore.event.eq(event)))
                .join(member)
                .on(member.rating.eq(rating))
                .join(semesterMember)
                .on(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.member.eq(member),
                        semesterMember.semester.eq(season.getSemester()),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED))
                .where(seasonScore.season.eq(season), eventScore.event.eq(event), eqDivision(division))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(seasonScore.score.desc())
                .fetch();

        List<RatingScoreRankingResponse> content =
                dtos.stream().map(RatingScoreRankingResponse::from).toList();

        JPAQuery<Long> countQuery = queryFactory
                .select(rating.count())
                .from(rating)
                .join(seasonScore)
                .on(seasonScore.rating.eq(rating).and(seasonScore.season.eq(season)))
                .join(eventScore)
                .on(eventScore.rating.eq(rating).and(eventScore.event.eq(event)))
                .join(member)
                .on(member.rating.eq(rating))
                .join(semesterMember)
                .on(
                        member.memberRole.in(MemberRole.REGULAR, MemberRole.ADMIN),
                        semesterMember.member.eq(member),
                        semesterMember.semester.eq(season.getSemester()),
                        semesterMember.applicationStatus.eq(ApplicationStatus.APPROVED))
                .where(seasonScore.season.eq(season), eventScore.event.eq(event), eqDivision(division));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression eqDivision(Division division) {
        return division != null ? seasonScore.division.eq(division) : null;
    }
}
