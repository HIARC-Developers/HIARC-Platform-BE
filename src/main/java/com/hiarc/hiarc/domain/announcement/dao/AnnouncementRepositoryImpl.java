package com.hiarc.hiarc.domain.announcement.dao;

import static com.hiarc.hiarc.domain.announcement.domain.QAnnouncement.announcement;
import static com.hiarc.hiarc.domain.member.domain.QMemberV3.memberV3;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.study.domain.QLecture.lecture;
import static com.hiarc.hiarc.domain.study.domain.QStudy.study;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import com.hiarc.hiarc.domain.announcement.dto.request.AdminAnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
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
public class AnnouncementRepositoryImpl implements AnnouncementRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<AnnouncementSimpleResponse> search(AnnouncementSearchRequest request, Pageable pageable) {
        List<AnnouncementSimpleResponse> content = queryFactory
                .select(Projections.constructor(
                        AnnouncementSimpleResponse.class,
                        announcement.id,
                        announcement.announcementType,
                        announcement.title,
                        announcement.createdAt,
                        announcement.study.id,
                        announcement.study.name,
                        announcement.lecture.round))
                .from(announcement)
                .join(announcement.semester, semester)
                .leftJoin(announcement.study, study)
                .leftJoin(announcement.lecture, lecture)
                .where(
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(true),
                        eqStudyIsPublic(request.announcementType()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(announcement.createdAt.desc())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(announcement.count())
                .from(announcement)
                .join(announcement.semester, semester)
                .where(
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(true),
                        eqStudyIsPublic(request.announcementType()));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public Page<AdminAnnouncementSimpleResponse> search(AdminAnnouncementSearchRequest request, Pageable pageable) {
        List<AdminAnnouncementSimpleResponse> content = queryFactory
                .select(Projections.constructor(
                        AdminAnnouncementSimpleResponse.class,
                        announcement.id,
                        announcement.announcementType,
                        announcement.title,
                        announcement.createdBy.id,
                        announcement.createdBy.name,
                        announcement.createdAt,
                        announcement.isPublic,
                        announcement.study.id,
                        announcement.study.name,
                        announcement.lecture.round))
                .from(announcement)
                .join(announcement.createdBy, memberV3)
                .join(announcement.semester, semester)
                .leftJoin(announcement.study, study)
                .leftJoin(announcement.lecture, lecture)
                .where(
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(request.isPublic()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(announcement.createdAt.desc())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(announcement.count())
                .from(announcement)
                .join(announcement.createdBy, memberV3)
                .join(announcement.semester, semester)
                .where(
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(request.isPublic()));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    @Override
    public NeighborAnnouncementDto findPrevAnnouncement(AnnouncementSearchRequest request, Announcement base) {
        return queryFactory
                .select(Projections.constructor(
                        NeighborAnnouncementDto.class,
                        announcement.id,
                        announcement.title,
                        announcement.study.id,
                        announcement.study.name,
                        announcement.lecture.round))
                .from(announcement)
                .join(announcement.createdBy, memberV3)
                .join(announcement.semester, semester)
                .leftJoin(announcement.study, study)
                .leftJoin(announcement.lecture, lecture)
                .where(
                        announcement.createdAt.lt(base.getCreatedAt()),
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(true))
                .orderBy(announcement.createdAt.desc())
                .limit(1)
                .fetchOne();
    }

    @Override
    public NeighborAnnouncementDto findNextAnnouncement(AnnouncementSearchRequest request, Announcement base) {
        return queryFactory
                .select(Projections.constructor(
                        NeighborAnnouncementDto.class,
                        announcement.id,
                        announcement.title,
                        announcement.study.id,
                        announcement.study.name,
                        announcement.lecture.round))
                .from(announcement)
                .join(announcement.createdBy, memberV3)
                .join(announcement.semester, semester)
                .leftJoin(announcement.study, study)
                .leftJoin(announcement.lecture, lecture)
                .where(
                        announcement.createdAt.gt(base.getCreatedAt()),
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(true))
                .orderBy(announcement.createdAt.asc())
                .limit(1)
                .fetchOne();
    }

    @Override
    public NeighborAnnouncementDto findPrevAnnouncement(AdminAnnouncementSearchRequest request, Announcement base) {
        return queryFactory
                .select(Projections.constructor(
                        NeighborAnnouncementDto.class,
                        announcement.id,
                        announcement.title,
                        announcement.study.id,
                        announcement.study.name,
                        announcement.lecture.round))
                .from(announcement)
                .join(announcement.createdBy, memberV3)
                .join(announcement.semester, semester)
                .leftJoin(announcement.study, study)
                .leftJoin(announcement.lecture, lecture)
                .where(
                        announcement.createdAt.lt(base.getCreatedAt()),
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(request.isPublic()))
                .orderBy(announcement.createdAt.desc())
                .limit(1)
                .fetchOne();
    }

    @Override
    public NeighborAnnouncementDto findNextAnnouncement(AdminAnnouncementSearchRequest request, Announcement base) {
        return queryFactory
                .select(Projections.constructor(
                        NeighborAnnouncementDto.class,
                        announcement.id,
                        announcement.title,
                        announcement.study.id,
                        announcement.study.name,
                        announcement.lecture.round))
                .from(announcement)
                .join(announcement.createdBy, memberV3)
                .join(announcement.semester, semester)
                .leftJoin(announcement.study, study)
                .leftJoin(announcement.lecture, lecture)
                .where(
                        announcement.createdAt.gt(base.getCreatedAt()),
                        eqAnnouncementType(request.announcementType()),
                        eqSemesterId(request.semesterId()),
                        containsTitle(request.title()),
                        eqIsPublic(request.isPublic()))
                .orderBy(announcement.createdAt.asc())
                .limit(1)
                .fetchOne();
    }

    @Override
    public Page<AnnouncementSimpleResponse> findStudyAnnouncements(Long studyId, Boolean isPublic, Pageable pageable) {
        List<AnnouncementSimpleResponse> content = queryFactory
                .select(Projections.constructor(
                        AnnouncementSimpleResponse.class,
                        announcement.id,
                        announcement.announcementType,
                        announcement.title,
                        announcement.createdAt,
                        announcement.study.id,
                        announcement.study.name,
                        announcement.lecture.round))
                .from(announcement)
                .leftJoin(announcement.study, study)
                .leftJoin(announcement.lecture, lecture)
                .where(
                        announcement.study.id.eq(studyId),
                        announcement.announcementType.eq(AnnouncementType.STUDY),
                        announcement.lecture.isNull(),
                        isPublic != null ? announcement.isPublic.eq(isPublic) : null)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(announcement.createdAt.desc())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(announcement.count())
                .from(announcement)
                .where(
                        announcement.study.id.eq(studyId),
                        announcement.announcementType.eq(AnnouncementType.STUDY),
                        announcement.lecture.isNull(),
                        isPublic != null ? announcement.isPublic.eq(isPublic) : null);

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression eqAnnouncementType(AnnouncementType type) {
        return type != null ? announcement.announcementType.eq(type) : null;
    }

    private BooleanExpression eqSemesterId(Long semesterId) {
        return semesterId != null ? announcement.semester.id.eq(semesterId) : null;
    }

    private BooleanExpression containsTitle(String title) {
        return StringUtils.hasText(title) ? announcement.title.containsIgnoreCase(title) : null;
    }

    private BooleanExpression eqIsPublic(Boolean isPublic) {
        return isPublic != null ? announcement.isPublic.eq(isPublic) : null;
    }

    private BooleanExpression eqStudyIsPublic(AnnouncementType announcementType) {
        return announcement.announcementType.ne(AnnouncementType.STUDY).or(study.isPublic.isTrue());
    }
}
