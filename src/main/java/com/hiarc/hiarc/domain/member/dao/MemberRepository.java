package com.hiarc.hiarc.domain.member.dao;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.OauthProvider;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    /** OIDC 1차 키 조회 — sub 단독이 아니라 provider 와 함께 봐야 Google/LinearSolve 신원이 섞이지 않는다. */
    Optional<Member> findByOauthProviderAndOauthId(OauthProvider oauthProvider, String oauthId);

    Optional<Member> findByLinearSolveHandle(String linearSolveHandle);

    /** LinearSolve 는 대소문자 무관 조회 후 정규화된 핸들을 응답하므로, 매칭도 대소문자를 무시한다. */
    Optional<Member> findByLinearSolveHandleIgnoreCase(String linearSolveHandle);

    /** 이메일 인증 시 타 회원 중복 확인용. */
    Optional<Member> findByEmail(String email);

    Optional<Member> findByStudentId(String studentId);

    List<Member> findByMemberRoleOrMemberRole(MemberRole role1, MemberRole role2);

    @Modifying
    @Query("UPDATE Member m SET m.memberRole = :newRole WHERE m.memberRole = :oldRole")
    int updateMemberRoleByRole(@Param("oldRole") MemberRole oldRole, @Param("newRole") MemberRole newRole);
}
