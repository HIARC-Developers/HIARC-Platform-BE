package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.study.domain.QStudy.study;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.util.StringUtils;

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
                        isCurrentSemester(),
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
                        isCurrentSemester(),
                        study.studyStatus.in(
                                ActiveStatus.PRE_OPEN,
                                ActiveStatus.RECRUITING,
                                ActiveStatus.IN_PROGRESS,
                                ActiveStatus.CLOSED))
                .fetch();
    }

    @Override
    public Page<AllStudyResponse> findAllWithInstructor(Long semesterId, String studyName, Pageable pageable) {
        // 메인 쿼리
        List<AllStudyResponse> content = queryFactory
                .select(Projections.constructor(
                        AllStudyResponse.class,
                        study.id,
                        study.name,
                        semester.semesterYear,
                        semester.semesterType,
                        study.studyStatus,
                        study.difficulty,
                        member.id,
                        member.name,
                        member.bojHandle))
                .from(study)
                .join(study.semester, semester)
                .join(study.instructor, member)
                .where(semesterIdEq(semesterId), studyNameContains(studyName))
                .orderBy(semester.semesterYear.desc(), semester.semesterType.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        // 카운트 쿼리
        long total = queryFactory
                .select(study.count())
                .from(study)
                .join(study.semester, semester)
                .where(semesterIdEq(semesterId), studyNameContains(studyName))
                .fetchOne();

        return new PageImpl<>(content, pageable, total);
    }

    // 동적 쿼리를 위한 BooleanExpression 메서드들
    private BooleanExpression semesterIdEq(Long semesterId) {
        return semesterId != null ? semester.id.eq(semesterId) : null;
    }

    private BooleanExpression studyNameContains(String studyName) {
        return StringUtils.hasText(studyName) ? study.name.containsIgnoreCase(studyName) : null;
    }

    // 현재 학기인지 확인하는 메서드
    private BooleanExpression isCurrentSemester() {
        LocalDate now = LocalDate.now();
        int currentYear = now.getYear();
        int currentMonth = now.getMonthValue();

        // 1학기: 3월~8월, 2학기: 9월~2월
        SemesterType currentSemesterType;
        if (currentMonth >= 3 && currentMonth <= 8) {
            currentSemesterType = SemesterType.FIRST;
        } else {
            currentSemesterType = SemesterType.SECOND;
            // 9월~12월은 현재 연도, 1월~2월은 이전 연도
            if (currentMonth >= 1 && currentMonth <= 2) {
                currentYear = currentYear - 1;
            }
        }

        return semester.semesterYear.eq(currentYear).and(semester.semesterType.eq(currentSemesterType));
    }
}
