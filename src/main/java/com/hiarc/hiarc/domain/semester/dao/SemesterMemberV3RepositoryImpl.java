package com.hiarc.hiarc.domain.semester.dao;

import static com.hiarc.hiarc.domain.common.status.ApplicationStatus.APPROVED;
import static com.hiarc.hiarc.domain.member.domain.QMemberV3.memberV3;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.semester.domain.QSemesterMemberV3.semesterMemberV3;
import static com.hiarc.hiarc.domain.study.domain.QStudent.student;
import static com.hiarc.hiarc.domain.study.domain.QStudy.study;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dto.SemesterInfoDto;
import com.hiarc.hiarc.domain.member.dto.StudyInfoDto;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.util.StringUtils;

@RequiredArgsConstructor
public class SemesterMemberV3RepositoryImpl implements SemesterMemberV3RepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<MemberSearchResponse> search(MemberSearchRequest request, Pageable pageable) {
        // 1. 메인 쿼리: SemesterMemberV3에서 APPROVED 상태인 멤버들을 조회
        List<SemesterMemberSearchResult> content = queryFactory
                .select(Projections.constructor(
                        SemesterMemberSearchResult.class,
                        memberV3.id,
                        memberV3.name,
                        memberV3.handle,
                        memberV3.studentId,
                        memberV3.phoneAddress,
                        memberV3.memberRole))
                .from(semesterMemberV3)
                .join(semesterMemberV3.member, memberV3)
                .join(semesterMemberV3.semester, semester)
                .where(buildWhereClause(request), semesterMemberV3.applicationStatus.eq(APPROVED))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        // 2. 각 멤버에 대해 studies와 participatedSemesters 정보를 조회
        List<MemberSearchResponse> result = content.stream()
                .map(resultItem -> buildMemberSearchResponse(resultItem, request.semesterId()))
                .collect(Collectors.toList());

        // 3. 카운트 쿼리
        JPAQuery<Long> countQuery = queryFactory
                .select(semesterMemberV3.count())
                .from(semesterMemberV3)
                .join(semesterMemberV3.member, memberV3)
                .join(semesterMemberV3.semester, semester)
                .where(buildWhereClause(request), semesterMemberV3.applicationStatus.eq(APPROVED));

        return PageableExecutionUtils.getPage(result, pageable, countQuery::fetchOne);
    }

    private BooleanBuilder buildWhereClause(MemberSearchRequest request) {
        BooleanBuilder builder = new BooleanBuilder();

        if (StringUtils.hasText(request.name())) {
            builder.and(memberV3.name.containsIgnoreCase(request.name()));
        }

        if (StringUtils.hasText(request.handle())) {
            builder.and(memberV3.handle.containsIgnoreCase(request.handle()));
        }

        if (request.semesterId() != null) {
            builder.and(semester.id.eq(request.semesterId()));
        }

        if (request.memberRole() != null) {
            if (request.memberRole() == MemberRole.ASSOCIATE || request.memberRole() == MemberRole.REGULAR) {
                builder.and(memberV3.memberRole.eq(request.memberRole()));
            }
            // 이외의 경우는 필터링하지 않음 (전부 조회)
        }

        return builder;
    }

    private MemberSearchResponse buildMemberSearchResponse(SemesterMemberSearchResult result, Long semesterId) {
        // 4. studies 조회: request의 semester에 수강한 Study 정보
        List<StudyInfoDto> studies = List.of(); // 기본값은 빈 리스트
        if (semesterId != null && semesterId > 0) {
            studies = queryFactory
                    .select(Projections.constructor(StudyInfoDto.class, study.id, study.name))
                    .from(student)
                    .join(student.study, study)
                    .join(study.semester, semester)
                    .where(student.member.id.eq(result.memberId()), semester.id.eq(semesterId))
                    .fetch();
        }

        // 5. participatedSemesters 조회: 해당 멤버가 참여한 다른 학기들
        List<SemesterInfoDto> participatedSemesters = List.of(); // 기본값은 빈 리스트
        if (semesterId != null && semesterId > 0) {
            participatedSemesters = queryFactory
                    .select(Projections.constructor(
                            SemesterInfoDto.class, semester.id, semester.semesterYear, semester.semesterType))
                    .from(semesterMemberV3)
                    .join(semesterMemberV3.semester, semester)
                    .where(semesterMemberV3.member.id.eq(result.memberId()), semester.id.ne(semesterId))
                    .fetch();
        }

        return new MemberSearchResponse(
                result.memberId(),
                result.name(),
                result.handle(),
                result.studentId(),
                result.phoneAddress(),
                studies,
                participatedSemesters,
                result.memberRole());
    }

    // 중간 결과를 위한 DTO
    public record SemesterMemberSearchResult(
            Long memberId, String name, String handle, String studentId, String phoneAddress, MemberRole memberRole) {}
}
