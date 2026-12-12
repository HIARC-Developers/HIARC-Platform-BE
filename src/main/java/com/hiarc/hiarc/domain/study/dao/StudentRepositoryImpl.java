package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QMemberV3.memberV3;
import static com.hiarc.hiarc.domain.study.domain.QStudent.student;

import com.hiarc.hiarc.domain.study.domain.Student;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class StudentRepositoryImpl implements StudentRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<Student> findStudyMembersWithDetails(Long studyId) {
        // 2. select 절에서 엔티티 자체를 조회
        return queryFactory
                .select(student)
                .from(student)
                .join(student.member, memberV3)
                .fetchJoin() // N+1 문제 방지를 위해 fetchJoin 사용
                .where(student.study.id.eq(studyId))
                .fetch();
    }
}
