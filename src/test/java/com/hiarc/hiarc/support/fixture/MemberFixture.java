package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 회원({@link MemberV3}) 테스트 픽스처.
 *
 * <p>MemberV3 는 public 생성 경로가 없으므로(빌더 private) 실제 생성 흐름과 동일하게
 * {@link MemberV3#createGuestOf(SolvedAcMemberInfo)} + 의도 메서드로 조립하고, DB 생성 값인 id 만 리플렉션으로 부여한다(픽스처 계약).
 *
 * <p>solved.ac 계정 번호는 id 가 있으면 {@code 100000 + id}, 없으면 픽스처 전역 순번으로 정한다. 같은 테스트 안에서 겹치지 않으면 된다.
 * 이메일은 생성 시점이 아니라 인증 성공 시 채워지므로 {@link MemberV3#verifyEmail(String)} 으로 부여한다 — 즉 모든 픽스처 회원은 이메일 인증을
 * 마친 상태다.
 */
public final class MemberFixture {

    private static final AtomicLong SOLVEDAC_USER_ID_SEQ = new AtomicLong(900_000);

    private MemberFixture() {}

    /** 비회원 (solved.ac 로그인 완료 / signup 미완료). */
    public static MemberV3 guest() {
        return guest(null);
    }

    public static MemberV3 guest(Long id) {
        return create(id, "테스트회원", MemberRole.GUEST, AdminRole.NONE, false, null);
    }

    /** 정회원 (학회 가입 완료). */
    public static MemberV3 regular() {
        return regular(null);
    }

    public static MemberV3 regular(Long id) {
        return create(id, "테스트회원", MemberRole.REGULAR, AdminRole.NONE, true, null);
    }

    /** 지정 solved.ac 핸들을 가진 정회원. */
    public static MemberV3 regular(Long id, String handle) {
        return create(id, "테스트회원", MemberRole.REGULAR, AdminRole.NONE, true, handle);
    }

    /** 준회원 (활동 학기 아님). */
    public static MemberV3 associate(Long id) {
        return create(id, "테스트회원", MemberRole.ASSOCIATE, AdminRole.NONE, true, null);
    }

    /** 관리자. */
    public static MemberV3 admin() {
        return admin(null);
    }

    public static MemberV3 admin(Long id) {
        return create(id, "테스트회원", MemberRole.ADMIN, AdminRole.PRESIDENT, true, null);
    }

    /** 테스트 설정({@code hiarc.official-account.solvedac-user-id})과 일치시켜야 하는 공식 계정의 solved.ac 계정 번호. */
    public static final long OFFICIAL_SOLVEDAC_USER_ID = 777_777L;

    /** 학기 전환 강등에서 제외되는 공식 계정 — 판정 축은 핸들이 아니라 solved.ac 계정 번호다. */
    public static MemberV3 officialAdmin(Long id) {
        return createBase(
                id,
                "공식계정",
                "hiarc.official@gmail.com",
                OFFICIAL_SOLVEDAC_USER_ID,
                MemberRole.ADMIN,
                AdminRole.PRESIDENT,
                true,
                "hiarc_official");
    }

    /** 스터디 강사로 사용할 정회원. */
    public static MemberV3 instructor() {
        return instructor(null);
    }

    public static MemberV3 instructor(Long id) {
        return create(id, "강사", MemberRole.REGULAR, AdminRole.NONE, true, null);
    }

    /** 리포지토리 테스트 영속화용 이름 기반 정회원 — id 는 DB 가 생성. handle = {@code name_handle}, email = {@code name@hiarc.test}. */
    public static MemberV3 regularNamed(String name) {
        return createBase(
                null,
                name,
                name + "@hiarc.test",
                SOLVEDAC_USER_ID_SEQ.incrementAndGet(),
                MemberRole.REGULAR,
                AdminRole.NONE,
                true,
                name + "_handle");
    }

    private static MemberV3 create(
            Long id, String name, MemberRole memberRole, AdminRole adminRole, boolean signupCompleted, String handle) {
        return createBase(
                id,
                name,
                "member" + (id == null ? "" : id) + "@hiarc.test",
                id == null ? SOLVEDAC_USER_ID_SEQ.incrementAndGet() : 100_000 + id,
                memberRole,
                adminRole,
                signupCompleted,
                handle);
    }

    private static MemberV3 createBase(
            Long id,
            String name,
            String email,
            long solvedAcUserId,
            MemberRole memberRole,
            AdminRole adminRole,
            boolean signupCompleted,
            String handle) {
        MemberV3 member = MemberV3.createGuestOf(new SolvedAcMemberInfo(solvedAcUserId, handle));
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
