package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.study.domain.QStudyMember.studyMember;

import com.hiarc.hiarc.domain.study.dto.response.StudyMemberDetailResponse;
import com.querydsl.core.types.Projections;

@Repository
@RequiredArgsConstructor
public class StudyMemberRepositoryImpl implements StudyMemberRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<StudyMemberDetailResponse> findStudyMembersWithDetails(Long studyId) {
        return queryFactory
                .select(Projections.constructor(
                        StudyMemberDetailResponse.class,
                        member.id,
                        member.name,
                        member.bojHandle,
                        studyMember.attendance.presentCount,
                        studyMember.assignment.completedCount))
                .from(studyMember)
                .join(studyMember.member, member)
                .where(studyMember.study.id.eq(studyId))
                .fetch();
    }
}
