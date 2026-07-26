package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Rating;

/**
 * Member 테스트 픽스처.
 *
 * <p>Member 는 클래스 레벨 public {@code @Builder}(id 포함)를 노출하므로 builder 로 직접 생성한다. 날짜/시간 상대값이 필요 없는 순수 엔티티라
 * 고정 더미 값을 사용한다.
 */
public final class MemberFixture {

    private MemberFixture() {}

    /** 비회원 (google 로그인 완료 / signup 미완료). */
    public static Member guest() {
        return guest(null);
    }

    public static Member guest(Long id) {
        return baseBuilder(id, MemberRole.GUEST, AdminRole.NONE)
                .isSignupCompleted(false)
                .build();
    }

    /** 정회원 (학회 가입 완료). */
    public static Member regular() {
        return regular(null);
    }

    public static Member regular(Long id) {
        return baseBuilder(id, MemberRole.REGULAR, AdminRole.NONE)
                .isSignupCompleted(true)
                .build();
    }

    /** 관리자. */
    public static Member admin() {
        return admin(null);
    }

    public static Member admin(Long id) {
        return baseBuilder(id, MemberRole.ADMIN, AdminRole.PRESIDENT)
                .isSignupCompleted(true)
                .build();
    }

    /** 스터디 강사로 사용할 정회원. */
    public static Member instructor() {
        return instructor(null);
    }

    public static Member instructor(Long id) {
        return baseBuilder(id, MemberRole.REGULAR, AdminRole.NONE)
                .name("강사")
                .isSignupCompleted(true)
                .build();
    }

    private static Member.MemberBuilder baseBuilder(Long id, MemberRole memberRole, AdminRole adminRole) {
        return Member.builder()
                .id(id)
                .name("테스트회원")
                .email("member" + (id == null ? "" : id) + "@hiarc.test")
                .phoneAddress("010-0000-0000")
                .studentId("C0" + (id == null ? "00000" : String.format("%05d", id)))
                .grade(Grade.FRESHMAN)
                .oauthId("oauth-" + (id == null ? "x" : id))
                .memberRole(memberRole)
                .adminRole(adminRole)
                .department("컴퓨터공학과")
                .isDoubleMajor(false)
                .rating(Rating.createEmptyRating());
    }
}
