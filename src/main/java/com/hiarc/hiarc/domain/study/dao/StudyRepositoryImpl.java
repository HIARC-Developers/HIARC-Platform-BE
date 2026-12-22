package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QLegacyMember.legacyMember;
import static com.hiarc.hiarc.domain.member.domain.QMemberV3.memberV3;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.study.domain.QStudy.study;

import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.util.StringUtils;

@RequiredArgsConstructor
public class StudyRepositoryImpl implements StudyRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    // 전환 전 스터디는 새 강사가 없어 inner join 이면 목록에서 빠지므로, 강사 참조는 둘 다 LEFT JOIN

    @Override
    public Page<AllStudyResponse> findAllWithInstructor(Long semesterId, String studyName, Pageable pageable) {
        // studyStatus 는 컬럼이 아닌 계산값이라, 전체 조회 후 메모리에서 정렬과 페이지네이션 처리
        List<Study> allStudies = queryFactory
                .select(study)
                .from(study)
                .join(study.semester, semester)
                .leftJoin(study.instructor, memberV3)
                .fetchJoin()
                .leftJoin(study.legacyInstructor, legacyMember)
                .fetchJoin()
                .where(semesterIdEq(semesterId), studyNameContains(studyName), study.isPublic.isTrue())
                .orderBy(semester.semesterYear.desc(), semester.semesterType.desc())
                .fetch();

        allStudies.sort(Comparator.comparingInt(s -> s.getStudyStatus().ordinal()));

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allStudies.size());

        List<Study> studies = allStudies.subList(start, end);
        List<AllStudyResponse> content =
                studies.stream().map(AllStudyResponse::from).toList();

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
        // studyStatus 는 컬럼이 아닌 계산값이라, 전체 조회 후 메모리에서 정렬과 페이지네이션 처리
        List<Study> allStudies = queryFactory
                .select(study)
                .from(study)
                .join(study.semester, semester)
                .leftJoin(study.instructor, memberV3)
                .fetchJoin()
                .leftJoin(study.legacyInstructor, legacyMember)
                .fetchJoin()
                .where(semesterIdEq(semesterId))
                .orderBy(semester.semesterYear.desc(), semester.semesterType.desc())
                .fetch();

        allStudies.sort(Comparator.comparingInt(s -> s.getStudyStatus().ordinal()));

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allStudies.size());

        List<Study> studies = allStudies.subList(start, end);
        List<AllStudyResponse> content =
                studies.stream().map(AllStudyResponse::from).toList();

        long total = queryFactory
                .select(study.count())
                .from(study)
                .join(study.semester, semester)
                .where(semesterIdEq(semesterId))
                .fetchFirst();

        return new PageImpl<>(content, pageable, total);
    }

    private BooleanExpression semesterIdEq(Long semesterId) {
        return semesterId != null ? semester.id.eq(semesterId) : null;
    }

    private BooleanExpression studyNameContains(String studyName) {
        return StringUtils.hasText(studyName) ? study.name.containsIgnoreCase(studyName) : null;
    }
}
