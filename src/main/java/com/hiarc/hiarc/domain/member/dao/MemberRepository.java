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

    /**
     * 핸들 조회 — <b>대소문자를 무시하는 이 메서드가 유일한 경로다.</b>
     *
     * <p>정확 일치 버전({@code findByLinearSolveHandle})은 삭제했다. LinearSolve 는 조회를 대소문자 무관으로 받고 응답에는
     * <b>정규화된 핸들</b>을 돌려주므로, 우리 쪽만 정확 일치로 찾으면 대소문자가 어긋나는 순간 <b>예외 없이 조용히
     * {@code Optional.empty()}</b> 가 되어 "회원 없음" 으로 오인된다.
     *
     * <p>DB 에도 {@code ux_member_linear_solve_handle} 이 {@code lower(linear_solve_handle)} 유니크로 걸려 있어
     * 대소문자만 다른 두 회원은 존재할 수 없다(V7).
     */
    Optional<Member> findByLinearSolveHandleIgnoreCase(String linearSolveHandle);

    /** 이메일 인증 시 타 회원 중복 확인용. */
    Optional<Member> findByEmail(String email);

    Optional<Member> findByStudentId(String studentId);

    List<Member> findByMemberRoleOrMemberRole(MemberRole role1, MemberRole role2);

    @Modifying
    @Query("UPDATE Member m SET m.memberRole = :newRole WHERE m.memberRole = :oldRole")
    int updateMemberRoleByRole(@Param("oldRole") MemberRole oldRole, @Param("newRole") MemberRole newRole);
}
