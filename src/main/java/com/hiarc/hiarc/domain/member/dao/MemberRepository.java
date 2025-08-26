package com.hiarc.hiarc.domain.member.dao;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByOauthId(String oauthId);

    Optional<Member> findByBojHandle(String bojHandle);

    Optional<Member> findByStudentId(String studentId);

    List<Member> findByMemberRoleOrMemberRole(MemberRole role1, MemberRole role2);

    @Modifying
    @Query("UPDATE Member m SET m.memberRole = :newRole WHERE m.memberRole = :oldRole")
    int updateMemberRoleByRole(@Param("oldRole") MemberRole oldRole, @Param("newRole") MemberRole newRole);
}
