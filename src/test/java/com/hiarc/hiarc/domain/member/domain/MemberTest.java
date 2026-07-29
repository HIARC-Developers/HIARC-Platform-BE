package com.hiarc.hiarc.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link Member} 엔티티 단위 테스트.
 *
 * <p>게스트 생성과 다중 선택(languages/motivations)의 CSV 왕복·공백 처리를 검증한다.
 */
class MemberTest {

    @Nested
    @DisplayName("createGuestOf()")
    class CreateGuestOf {

        @Test
        @DisplayName("OAuth2User로부터 게스트 회원을 생성한다")
        void createsGuest() {
            OAuth2User oAuth2User = new DefaultOAuth2User(
                    List.of(new SimpleGrantedAuthority("ROLE_USER")),
                    Map.of("sub", "oauth-123", "email", "guest@hiarc.test"),
                    "sub");

            Member member = Member.createGuestOf(oAuth2User);

            assertThat(member.getEmail()).isEqualTo("guest@hiarc.test");
            assertThat(member.getOauthId()).isEqualTo("oauth-123");
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.GUEST);
            assertThat(member.getAdminRole()).isEqualTo(AdminRole.NONE);
            assertThat(member.getIsSignupCompleted()).isFalse();
            assertThat(member.getRating()).isNotNull();
        }
    }

    @Nested
    @DisplayName("languages / motivations CSV 처리")
    class CsvFields {

        /** public 생성 경로가 없으므로 게스트 생성 흐름으로 빈 회원을 만든다. */
        private Member emptyMember() {
            OAuth2User oAuth2User = new DefaultOAuth2User(
                    List.of(new SimpleGrantedAuthority("ROLE_USER")),
                    Map.of("sub", "oauth-csv", "email", "csv@hiarc.test"),
                    "sub");
            return Member.createGuestOf(oAuth2User);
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
