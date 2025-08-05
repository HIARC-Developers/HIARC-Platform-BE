package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QMember.member;
import static com.hiarc.hiarc.domain.study.domain.QStudyMember.studyMember;

import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StudyMemberRepositoryImpl implements StudyMemberRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<StudyMember> findStudyMembersWithDetails(Long studyId) {
        // 2. select 절에서 엔티티 자체를 조회
        return queryFactory
                .select(studyMember)
                .from(studyMember)
                .join(studyMember.member, member)
                .fetchJoin() // N+1 문제 방지를 위해 fetchJoin 사용
                .where(studyMember.study.id.eq(studyId))
                .fetch();
    }
}
