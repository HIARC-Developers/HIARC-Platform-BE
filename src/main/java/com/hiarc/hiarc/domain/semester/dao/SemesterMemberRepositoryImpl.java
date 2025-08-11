package com.hiarc.hiarc.domain.semester.dao;

import static com.hiarc.hiarc.domain.common.status.ApplicationStatus.APPROVED;
import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.semester.domain.QSemester.semester;
import static com.hiarc.hiarc.domain.semester.domain.QSemesterMember.semesterMember;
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
public class SemesterMemberRepositoryImpl implements SemesterMemberRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<MemberSearchResponse> search(MemberSearchRequest request, Pageable pageable) {
        // 1. 메인 쿼리: SemesterMember에서 APPROVED 상태인 멤버들을 조회
        List<SemesterMemberSearchResult> content = queryFactory
                .select(Projections.constructor(
                        SemesterMemberSearchResult.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        member.studentId,
                        member.phoneAddress,
                        semesterMember.memberRole))
                .from(semesterMember)
                .join(semesterMember.member, member)
                .join(semesterMember.semester, semester)
                .where(buildWhereClause(request), semesterMember.applicationStatus.eq(APPROVED))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        // 2. 각 멤버에 대해 studies와 participatedSemesters 정보를 조회
        List<MemberSearchResponse> result = content.stream()
                .map(resultItem -> buildMemberSearchResponse(resultItem, request.getSemester()))
                .collect(Collectors.toList());

        // 3. 카운트 쿼리
        JPAQuery<Long> countQuery = queryFactory
                .select(semesterMember.count())
                .from(semesterMember)
                .join(semesterMember.member, member)
                .join(semesterMember.semester, semester)
                .where(buildWhereClause(request), semesterMember.applicationStatus.eq(APPROVED));

        return PageableExecutionUtils.getPage(result, pageable, countQuery::fetchOne);
    }

    private BooleanBuilder buildWhereClause(MemberSearchRequest request) {
        BooleanBuilder builder = new BooleanBuilder();

        if (StringUtils.hasText(request.getName())) {
            builder.and(member.name.containsIgnoreCase(request.getName()));
        }

        if (StringUtils.hasText(request.getBojHandle())) {
            builder.and(member.bojHandle.containsIgnoreCase(request.getBojHandle()));
        }

        if (request.getSemester() != null) {
            builder.and(semester.id.eq(request.getSemester()));
        }

        if (request.getMemberRole() != null) {
            if (request.getMemberRole() == MemberRole.ASSOCIATE || request.getMemberRole() == MemberRole.REGULAR) {
                builder.and(semesterMember.memberRole.eq(request.getMemberRole()));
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
                    .select(Projections.constructor(StudyInfoDto.class, study.id, study.difficulty, study.name))
                    .from(student)
                    .join(student.study, study)
                    .join(study.semester, semester)
                    .where(student.member.id.eq(result.getMemberId()), semester.id.eq(semesterId))
                    .fetch();
        }

        // 5. participatedSemesters 조회: 해당 멤버가 참여한 다른 학기들
        List<SemesterInfoDto> participatedSemesters = List.of(); // 기본값은 빈 리스트
        if (semesterId != null && semesterId > 0) {
            participatedSemesters = queryFactory
                    .select(Projections.constructor(
                            SemesterInfoDto.class, semester.id, semester.semesterYear, semester.semesterType))
                    .from(semesterMember)
                    .join(semesterMember.semester, semester)
                    .where(semesterMember.member.id.eq(result.getMemberId()), semester.id.ne(semesterId))
                    .fetch();
        }

        return new MemberSearchResponse(
                result.getMemberId(),
                result.getName(),
                result.getBojHandle(),
                result.getStudentId(),
                result.getPhoneAddress(),
                studies,
                participatedSemesters,
                result.getMemberRole());
    }

    // 중간 결과를 위한 DTO
    public static class SemesterMemberSearchResult {
        private final Long memberId;
        private final String name;
        private final String bojHandle;
        private final String studentId;
        private final String phoneAddress;
        private final MemberRole memberRole;

        public SemesterMemberSearchResult(
                Long memberId,
                String name,
                String bojHandle,
                String studentId,
                String phoneAddress,
                MemberRole memberRole) {
            this.memberId = memberId;
            this.name = name;
            this.bojHandle = bojHandle;
            this.studentId = studentId;
            this.phoneAddress = phoneAddress;
            this.memberRole = memberRole;
        }

        // Getters
        public Long getMemberId() {
            return memberId;
        }

        public String getName() {
            return name;
        }

        public String getBojHandle() {
            return bojHandle;
        }

        public String getStudentId() {
            return studentId;
        }

        public String getPhoneAddress() {
            return phoneAddress;
        }

        public MemberRole getMemberRole() {
            return memberRole;
        }
    }
}
