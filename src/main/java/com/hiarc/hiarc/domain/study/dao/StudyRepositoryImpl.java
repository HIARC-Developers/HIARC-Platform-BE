package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.study.domain.QStudy.study;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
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
        List<Study> studies = queryFactory
                .select(study)
                .from(study)
                .join(study.semester, semester)
                .where(isCurrentSemester())
                .fetch();

        return studies.stream()
                .filter(study -> study.getStudyStatus() != ActiveStatus.PREPARING)
                .map(study -> PublicStudyResponse.from(study, study.getInstructor(), false))
                .toList();
    }

    @Override
    public List<Study> findPublicStudiesAsEntity() {
        List<Study> studies = queryFactory
                .select(study)
                .from(study)
                .join(study.semester, semester)
                .where(isCurrentSemester())
                .fetch();

        return studies.stream()
                .filter(study -> study.getStudyStatus() != ActiveStatus.PREPARING)
                .toList();
    }

    @Override
    public Page<AllStudyResponse> findAllWithInstructor(Long semesterId, String studyName, Pageable pageable) {
        // 전체 데이터를 가져와서 정렬 후 페이지네이션 적용
        List<Study> allStudies = queryFactory
                .select(study)
                .from(study)
                .join(study.semester, semester)
                .join(study.instructor, member)
                .where(semesterIdEq(semesterId), studyNameContains(studyName), study.isPublic.isTrue())
                .orderBy(semester.semesterYear.desc(), semester.semesterType.desc())
                .fetch();

        // studyStatus의 ordinal 순으로 정렬
        allStudies.sort((s1, s2) -> Integer.compare(
                s1.getStudyStatus().ordinal(), s2.getStudyStatus().ordinal()));

        // 정렬된 전체 데이터에서 페이지네이션 적용
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allStudies.size());

        List<Study> studies = allStudies.subList(start, end);
        List<AllStudyResponse> content =
                studies.stream().map(AllStudyResponse::from).toList();

        // 카운트 쿼리
        long total = queryFactory
                .select(study.count())
                .from(study)
                .join(study.semester, semester)
                .where(semesterIdEq(semesterId), studyNameContains(studyName), study.isPublic.isTrue())
                .fetchFirst();

        return new PageImpl<>(content, pageable, total);
    }

    @Override
    public Page<AllStudyResponse> findAllWithInstructor(Long semesterId, Pageable pageable) {
        // 전체 데이터를 가져와서 정렬 후 페이지네이션 적용
        List<Study> allStudies = queryFactory
                .select(study)
                .from(study)
                .join(study.semester, semester)
                .join(study.instructor, member)
                .where(semesterIdEq(semesterId))
                .orderBy(semester.semesterYear.desc(), semester.semesterType.desc())
                .fetch();

        // studyStatus의 ordinal 순으로 정렬
        allStudies.sort((s1, s2) -> Integer.compare(
                s1.getStudyStatus().ordinal(), s2.getStudyStatus().ordinal()));

        // 정렬된 전체 데이터에서 페이지네이션 적용
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allStudies.size());

        List<Study> studies = allStudies.subList(start, end);
        List<AllStudyResponse> content =
                studies.stream().map(AllStudyResponse::from).toList();

        // 카운트 쿼리
        long total = queryFactory
                .select(study.count())
                .from(study)
                .join(study.semester, semester)
                .where(semesterIdEq(semesterId))
                .fetchFirst();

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
