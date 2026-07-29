package com.hiarc.hiarc.domain.member.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link MemberRolePolicy} 단위 테스트.
 *
 * <p>등급 파생 규칙의 단일 진실 원천이므로 AdminRole × ApplicationStatus 전 조합을 고정한다. 관리자 임명/해제, 가입 승인, 학기 롤오버, 스터디장 자동
 * 승급 4개 경로가 모두 이 결과로 수렴해야 한다.
 */
class MemberRolePolicyTest {

    private final MemberRolePolicy memberRolePolicy = new MemberRolePolicy();

    @Nested
    @DisplayName("derive()")
    class Derive {

        @ParameterizedTest(name = "adminRole={0}, status={1} -> {2}")
        @CsvSource({
            // 운영진 직책이 있으면 신청 상태와 무관하게 ADMIN
            "PRESIDENT, APPROVED, ADMIN",
            "PRESIDENT, PENDING_APPROVAL, ADMIN",
            "PRESIDENT, REJECTED, ADMIN",
            "VICE_PRESIDENT, APPROVED, ADMIN",
            "SECRETARY, PENDING_APPROVAL, ADMIN",
            "STAFF, REJECTED, ADMIN",
            // 직책이 없으면 신청 상태로 파생
            "NONE, APPROVED, REGULAR",
            "NONE, PENDING_APPROVAL, ASSOCIATE",
            "NONE, REJECTED, ASSOCIATE",
        })
        @DisplayName("AdminRole × ApplicationStatus 전 조합")
        void allCombinations(AdminRole adminRole, ApplicationStatus status, MemberRole expected) {
            assertThat(memberRolePolicy.derive(adminRole, status)).isEqualTo(expected);
        }

        @ParameterizedTest
        @EnumSource(
                value = AdminRole.class,
                names = {"NONE"},
                mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("NONE이 아닌 모든 직책은 ADMIN으로 파생된다")
        void anyAdminRole_becomesAdmin(AdminRole adminRole) {
            assertThat(memberRolePolicy.derive(adminRole, ApplicationStatus.PENDING_APPROVAL))
                    .isEqualTo(MemberRole.ADMIN);
        }

        @Test
        @DisplayName("adminRole이 null이면 직책 없음으로 간주한다")
        void nullAdminRole_treatedAsNone() {
            assertThat(memberRolePolicy.derive(null, ApplicationStatus.APPROVED))
                    .isEqualTo(MemberRole.REGULAR);
            assertThat(memberRolePolicy.derive(null, ApplicationStatus.PENDING_APPROVAL))
                    .isEqualTo(MemberRole.ASSOCIATE);
        }

        @Test
        @DisplayName("status가 null이면 승인되지 않은 것으로 간주한다")
        void nullStatus_treatedAsNotApproved() {
            assertThat(memberRolePolicy.derive(AdminRole.NONE, null)).isEqualTo(MemberRole.ASSOCIATE);
        }

        @Test
        @DisplayName("GUEST는 파생 결과에 포함되지 않는다 — signup 이전 상태는 정책 범위 밖")
        void neverDerivesGuest() {
            for (AdminRole adminRole : AdminRole.values()) {
                for (ApplicationStatus status : ApplicationStatus.values()) {
                    assertThat(memberRolePolicy.derive(adminRole, status)).isNotEqualTo(MemberRole.GUEST);
                }
            }
        }
    }
}
