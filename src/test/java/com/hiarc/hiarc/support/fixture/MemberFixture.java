package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.security.oauth2.OidcMemberInfo;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Member 테스트 픽스처.
 *
 * <p>Member 는 public 생성 경로가 없으므로(빌더 private) 실제 생성 흐름과 동일하게
 * {@link Member#createGuestOf(OidcMemberInfo)} + 의도 메서드로 조립하고, DB 생성 값인 id 만 리플렉션으로 부여한다(픽스처 계약).
 *
 * <p>OIDC 전환 후 이메일은 생성 시점이 아니라 인증 성공 시 채워지므로, 픽스처는 {@link Member#verifyEmail(String)} 으로 이메일을 부여한다 —
 * 즉 모든 픽스처 회원은 이메일 인증을 마친 상태다.
 */
public final class MemberFixture {

    private MemberFixture() {}

    /** 비회원 (OIDC 로그인 완료 / signup 미완료). */
    public static Member guest() {
        return guest(null);
    }

    public static Member guest(Long id) {
        return create(id, "테스트회원", MemberRole.GUEST, AdminRole.NONE, false, null);
    }

    /** 정회원 (학회 가입 완료). */
    public static Member regular() {
        return regular(null);
    }

    public static Member regular(Long id) {
        return create(id, "테스트회원", MemberRole.REGULAR, AdminRole.NONE, true, null);
    }

    /** 지정 BOJ 핸들을 가진 정회원. */
    public static Member regular(Long id, String linearSolveHandle) {
        return create(id, "테스트회원", MemberRole.REGULAR, AdminRole.NONE, true, linearSolveHandle);
    }

    /** 준회원 (활동 학기 아님). */
    public static Member associate(Long id) {
        return create(id, "테스트회원", MemberRole.ASSOCIATE, AdminRole.NONE, true, null);
    }

    /** 관리자. */
    public static Member admin() {
        return admin(null);
    }

    public static Member admin(Long id) {
        return create(id, "테스트회원", MemberRole.ADMIN, AdminRole.PRESIDENT, true, null);
    }

    /** 테스트 설정({@code hiarc.official-account.linear-solve-handle})과 일치시켜야 하는 공식 계정 핸들. */
    public static final String OFFICIAL_ACCOUNT_LINEARSOLVE_HANDLE = "hiarc_official";

    /** 학기 전환 강등에서 제외되는 공식 계정 — 판정 축은 이메일이 아니라 BOJ 핸들이다. */
    public static Member officialAdmin(Long id) {
        return createBase(
                id,
                "공식계정",
                "hiarc.official@gmail.com",
                "oauth-official",
                MemberRole.ADMIN,
                AdminRole.PRESIDENT,
                true,
                OFFICIAL_ACCOUNT_LINEARSOLVE_HANDLE);
    }

    /** 스터디 강사로 사용할 정회원. */
    public static Member instructor() {
        return instructor(null);
    }

    public static Member instructor(Long id) {
        return create(id, "강사", MemberRole.REGULAR, AdminRole.NONE, true, null);
    }

    /**
     * 리포지토리 테스트 영속화용 이름 기반 정회원 — id 는 DB 가 생성. linearSolveHandle = {@code name_handle}, email =
     * {@code name@hiarc.test}.
     */
    public static Member regularNamed(String name) {
        return createBase(
                null,
                name,
                name + "@hiarc.test",
                "oauth-" + name,
                MemberRole.REGULAR,
                AdminRole.NONE,
                true,
                name + "_handle");
    }

    private static Member create(
            Long id,
            String name,
            MemberRole memberRole,
            AdminRole adminRole,
            boolean signupCompleted,
            String linearSolveHandle) {
        return createBase(
                id,
                name,
                "member" + (id == null ? "" : id) + "@hiarc.test",
                "oauth-" + (id == null ? "x" : id),
                memberRole,
                adminRole,
                signupCompleted,
                linearSolveHandle);
    }

    private static Member createBase(
            Long id,
            String name,
            String email,
            String oauthId,
            MemberRole memberRole,
            AdminRole adminRole,
            boolean signupCompleted,
            String linearSolveHandle) {
        Member member = Member.createGuestOf(new OidcMemberInfo(oauthId, linearSolveHandle));
        member.verifyEmail(email);
        member.updateMemberInfo(
                name,
                "010-0000-0000",
                "C0" + (id == null ? "00000" : String.format("%05d", id)),
                "컴퓨터공학과",
                false,
                Grade.FRESHMAN,
                null,
                List.of(),
                null,
                List.of(),
                null);
        member.updateMemberRole(memberRole);
        member.updateAdminRole(adminRole);
        if (signupCompleted) {
            member.completeSignup();
        }
        if (id != null) {
            ReflectionTestUtils.setField(member, "id", id);
        }
        return member;
    }
}
