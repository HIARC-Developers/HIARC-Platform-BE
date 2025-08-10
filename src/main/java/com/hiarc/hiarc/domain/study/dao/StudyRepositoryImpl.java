package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.study.domain.QStudy.study;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class StudyRepositoryImpl implements StudyRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<PublicStudyResponse> findPublicStudies() {
        return queryFactory
                .select(Projections.constructor(
                        PublicStudyResponse.class,
                        study.id,
                        study.studyStatus.stringValue(),
                        semester.semesterYear,
                        semester.semesterType.stringValue(),
                        study.difficulty.stringValue(),
                        study.name,
                        member.id,
                        member.name,
                        member.bojHandle))
                .from(study)
                .join(study.semester, semester)
                .where(
                        semester.startDate.loe(LocalDate.now()),
                        semester.endDate.goe(LocalDate.now()),
                        study.studyStatus.in(
                                ActiveStatus.PRE_OPEN,
                                ActiveStatus.RECRUITING,
                                ActiveStatus.IN_PROGRESS,
                                ActiveStatus.CLOSED))
                .fetch();
    }

    @Override
    public List<Study> findPublicStudiesAsEntity() {
        return queryFactory
                .select(study)
                .from(study)
                .join(study.semester, semester)
                .where(
                        semester.startDate.loe(LocalDate.now()),
                        semester.endDate.goe(LocalDate.now()),
                        study.studyStatus.in(
                                ActiveStatus.PRE_OPEN,
                                ActiveStatus.RECRUITING,
                                ActiveStatus.IN_PROGRESS,
                                ActiveStatus.CLOSED))
                .fetch();
    }
}
