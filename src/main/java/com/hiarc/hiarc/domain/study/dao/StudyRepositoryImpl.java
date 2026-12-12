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

    // 강사는 두 참조를 모두 LEFT JOIN 한다. 전환 전 스터디는 새 강사가 없어 inner join 이면 목록에서 빠진다.

    @Override
    public Page<AllStudyResponse> findAllWithInstructor(Long semesterId, String studyName, Pageable pageable) {
        // 전체 데이터를 가져와서 정렬 후 페이지네이션 적용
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

        // studyStatus의 ordinal 순으로 정렬
        allStudies.sort(Comparator.comparingInt(s -> s.getStudyStatus().ordinal()));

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
                .leftJoin(study.instructor, memberV3)
                .fetchJoin()
                .leftJoin(study.legacyInstructor, legacyMember)
                .fetchJoin()
                .where(semesterIdEq(semesterId))
                .orderBy(semester.semesterYear.desc(), semester.semesterType.desc())
                .fetch();

        // studyStatus의 ordinal 순으로 정렬
        allStudies.sort(Comparator.comparingInt(s -> s.getStudyStatus().ordinal()));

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
}
