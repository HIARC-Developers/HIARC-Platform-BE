package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.study.domain.QStudy.study;
import static com.hiarc.hiarc.domain.study.domain.QStudyMember.studyMember;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StudyRepositoryImpl implements StudyRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<AllStudyResponse> searchAllStudies(Pageable pageable) {
        List<AllStudyResponse> content = queryFactory
                .select(Projections.constructor(AllStudyResponse.class, study.id, study.name, member.name))
                .from(study)
                .leftJoin(study.studyMembers, studyMember)
                .leftJoin(studyMember.member, member)
                .where(studyMember.studyRole.eq(StudyRole.INSTRUCTOR))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory.select(study.count()).from(study);

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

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
                .leftJoin(study.studyMembers, studyMember)
                .leftJoin(studyMember.member, member)
                .where(studyMember
                        .studyRole
                        .eq(StudyRole.INSTRUCTOR)
                        .and(semester.startDate.loe(LocalDate.now()))
                        .and(semester.endDate.goe(LocalDate.now()))
                        .and(study.studyStatus.in(
                                ActiveStatus.PRE_OPEN,
                                ActiveStatus.RECRUITING,
                                ActiveStatus.IN_PROGRESS,
                                ActiveStatus.CLOSED)))
                .fetch();
    }
}
