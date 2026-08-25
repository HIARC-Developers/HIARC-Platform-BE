package com.hiarc.hiarc.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.global.security.oauth2.OidcMemberInfo;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link Member} 엔티티 단위 테스트.
 *
 * <p>OIDC 게스트 생성·이메일 인증·재바인딩·핸들 동기화 의도 메서드와 다중 선택(languages/motivations)의 CSV 왕복·공백 처리를 검증한다.
 */
class MemberTest {

    @Nested
    @DisplayName("createGuestOf()")
    class CreateGuestOf {

        @Test
        @DisplayName("OIDC 신원(sub·handle)으로 게스트 회원을 생성한다")
        void createsGuest() {
            Member member = Member.createGuestOf(new OidcMemberInfo("oauth-123", "hiarc_handle"));

            assertThat(member.getOauthId()).isEqualTo("oauth-123");
            assertThat(member.getOauthProvider()).isEqualTo(OauthProvider.LINEARSOLVE);
            assertThat(member.getLinearSolveHandle()).isEqualTo("hiarc_handle");
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.GUEST);
            assertThat(member.getAdminRole()).isEqualTo(AdminRole.NONE);
            assertThat(member.getIsSignupCompleted()).isFalse();
            assertThat(member.getRatingV2())
                    .as("레이팅은 더 이상 cascade 로 딸려 오지 않는다 — MemberService 가 RatingV2 를 명시적으로 저장한다")
                    .isNull();
        }

        @Test
        @DisplayName("provider가 이메일을 주지 않으므로 email과 emailVerifiedAt은 null이다")
        void leavesEmailUnset() {
            Member member = Member.createGuestOf(new OidcMemberInfo("oauth-123", "hiarc_handle"));

            assertThat(member.getEmail()).isNull();
            assertThat(member.getEmailVerifiedAt()).isNull();
        }
    }

    @Nested
    @DisplayName("의도 메서드")
    class IntentMethods {

        private Member guest() {
            return Member.createGuestOf(new OidcMemberInfo("sub-1", "handle1"));
        }

        @Test
        @DisplayName("verifyEmail()은 이메일과 인증 시각을 함께 기록한다")
        void verifyEmailRecordsBoth() {
            Member member = guest();
            LocalDateTime before = LocalDateTime.now();

            member.verifyEmail("a@mail.hongik.ac.kr");

            assertThat(member.getEmail()).isEqualTo("a@mail.hongik.ac.kr");
            assertThat(member.getEmailVerifiedAt()).isNotNull().isAfterOrEqualTo(before);
        }

        @Test
        @DisplayName("rebindToLinearSolve()는 oauthId를 이관하고 provider를 전환한다")
        void rebindSwitchesProvider() {
            Member member = guest();
            ReflectionTestUtils.setField(member, "oauthProvider", OauthProvider.GOOGLE);
            ReflectionTestUtils.setField(member, "oauthId", "google-sub");

            member.rebindToLinearSolve("linearsolve-sub");

            assertThat(member.getOauthId()).isEqualTo("linearsolve-sub");
            assertThat(member.getOauthProvider()).isEqualTo(OauthProvider.LINEARSOLVE);
        }

        @Test
        @DisplayName("syncLinearSolveHandle()은 정규화된 핸들로 갱신한다")
        void syncHandle() {
            Member member = guest();

            member.syncLinearSolveHandle("Renamed_Handle");

            assertThat(member.getLinearSolveHandle()).isEqualTo("Renamed_Handle");
        }
    }

    @Nested
    @DisplayName("languages / motivations CSV 처리")
    class CsvFields {

        /** public 생성 경로가 없으므로 게스트 생성 흐름으로 빈 회원을 만든다. */
        private Member emptyMember() {
            return Member.createGuestOf(new OidcMemberInfo("oauth-csv", "csv_handle"));
        }

        /** DB에 저장된 레거시 원시 CSV 값을 시뮬레이션한다 (public 주입 경로 없음). */
        private Member memberWithRawLanguages(String raw) {
            Member member = emptyMember();
            ReflectionTestUtils.setField(member, "languages", raw);
            return member;
        }

        @Test
        @DisplayName("콤마 문자열을 리스트로 파싱한다")
        void parsesCsvToList() {
            Member member = memberWithRawLanguages("Java, Python, C");

            assertThat(member.getLanguagesList()).containsExactly("Java", "Python", "C");
        }

        @Test
        @DisplayName("각 항목의 앞뒤 공백을 제거하고 빈 항목은 제외한다")
        void trimsAndDropsBlanks() {
            Member member = memberWithRawLanguages("Java,  Python ,, C ,");

            assertThat(member.getLanguagesList()).containsExactly("Java", "Python", "C");
        }

        @Test
        @DisplayName("null 또는 공백 문자열이면 빈 리스트를 반환한다")
        void nullOrBlankReturnsEmpty() {
            assertThat(memberWithRawLanguages(null).getLanguagesList()).isEmpty();
            assertThat(memberWithRawLanguages("   ").getLanguagesList()).isEmpty();
        }

        @Test
        @DisplayName("updateSurvey → getLanguagesList 왕복이 보존된다")
        void listRoundTrip() {
            Member member = emptyMember();

            member.updateSurvey(List.of("Java", "Kotlin"), null, List.of(), null);

            assertThat(member.getLanguages()).isEqualTo("Java, Kotlin");
            assertThat(member.getLanguagesList()).containsExactly("Java", "Kotlin");
            assertThat(member.hasLanguage("Kotlin")).isTrue();
            assertThat(member.hasLanguage("Go")).isFalse();
        }

        @Test
        @DisplayName("동기(motivations)도 동일하게 CSV 왕복된다")
        void motivationsRoundTrip() {
            Member member = emptyMember();
            ReflectionTestUtils.setField(member, "motivations", "성장, 친목");

            assertThat(member.getMotivationsList()).containsExactly("성장", "친목");
            assertThat(member.hasMotivation("성장")).isTrue();

            member.updateSurvey(List.of(), null, List.of("취업"), null);
            assertThat(member.getMotivations()).isEqualTo("취업");
        }

        @Test
        @DisplayName("빈 리스트를 지정하면 빈 문자열로 저장된다")
        void emptyListStoresEmptyString() {
            Member member = emptyMember();

            member.updateSurvey(List.of(), null, List.of(), null);

            assertThat(member.getLanguages()).isEmpty();
            assertThat(member.getLanguagesList()).isEmpty();
        }
    }
}
