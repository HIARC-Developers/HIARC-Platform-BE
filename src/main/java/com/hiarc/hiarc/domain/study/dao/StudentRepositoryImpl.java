package com.hiarc.hiarc.domain.study.dao;

import static com.hiarc.hiarc.domain.member.domain.QLegacyMember.legacyMember;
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
        // 전환 전 수강생(구 회원만 있는 행)도 명단에 남도록 두 회원 참조를 모두 LEFT JOIN 한다.
        return queryFactory
                .select(student)
                .from(student)
                .leftJoin(student.member, memberV3)
                .fetchJoin()
                .leftJoin(student.legacyMember, legacyMember)
                .fetchJoin()
                .where(student.study.id.eq(studyId))
                .orderBy(memberV3.name.coalesce(legacyMember.name).asc(), student.id.asc())
                .fetch();
    }
}
