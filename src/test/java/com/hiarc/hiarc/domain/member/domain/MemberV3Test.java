package com.hiarc.hiarc.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link MemberV3} 엔티티 단위 테스트.
 *
 * <p>solved.ac 게스트 생성, 핸들 동기화·반납, 공식 계정 판정, 이메일 인증 의도 메서드와 다중 선택(languages/motivations)의 CSV 왕복·공백 처리를
 * 검증한다.
 */
class MemberV3Test {

    private static MemberV3 guest(long solvedAcUserId, String handle) {
        return MemberV3.createGuestOf(new SolvedAcMemberInfo(solvedAcUserId, handle));
    }

    @Nested
    @DisplayName("createGuestOf()")
    class CreateGuestOf {

        @Test
        @DisplayName("solved.ac 계정 번호와 핸들로 게스트 회원을 생성한다")
        void createsGuest() {
            MemberV3 member = guest(123L, "hiarc_handle");

            assertThat(member.getSolvedAcUserId()).isEqualTo(123L);
            assertThat(member.getHandle()).isEqualTo("hiarc_handle");
            assertThat(member.getHandleStaleAt()).isNull();
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.GUEST);
            assertThat(member.getAdminRole()).isEqualTo(AdminRole.NONE);
            assertThat(member.getIsSignupCompleted()).isFalse();
        }

        @Test
        @DisplayName("solved.ac 는 이메일을 주지 않으므로 email과 emailVerifiedAt은 null이다")
        void leavesEmailUnset() {
            MemberV3 member = guest(123L, "hiarc_handle");

            assertThat(member.getEmail()).isNull();
            assertThat(member.getEmailVerifiedAt()).isNull();
        }
    }

    @Nested
    @DisplayName("핸들")
    class Handle {

        @Test
        @DisplayName("releaseHandle()은 핸들을 비우고 반납 시각을 남긴다")
        void releaseClearsHandle() {
            MemberV3 member = guest(1L, "old_handle");
            OffsetDateTime now = OffsetDateTime.parse("2026-12-12T12:00:00+09:00");

            member.releaseHandle(now);

            assertThat(member.getHandle()).isNull();
            assertThat(member.getHandleStaleAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("syncHandle()은 새 핸들을 넣고 반납 표시를 지운다")
        void syncRestoresHandle() {
            MemberV3 member = guest(1L, "old_handle");
            member.releaseHandle(OffsetDateTime.now());

            member.syncHandle("new_handle");

            assertThat(member.getHandle()).isEqualTo("new_handle");
            assertThat(member.getHandleStaleAt()).isNull();
        }

        @Test
        @DisplayName("markHandleStale()은 핸들을 두고 처음 관측한 시각만 남긴다")
        void markHandleStaleKeepsHandleAndFirstTime() {
            MemberV3 member = guest(1L, "old_handle");
            OffsetDateTime first = OffsetDateTime.parse("2026-12-12T12:00:00+09:00");

            member.markHandleStale(first);
            member.markHandleStale(first.plusHours(1));

            assertThat(member.getHandle()).isEqualTo("old_handle");
            assertThat(member.getHandleStaleAt()).isEqualTo(first);
        }

        @Test
        @DisplayName("needsHandleRecheck()는 핸들이 낡았거나 비어 있으면 참이다")
        void needsHandleRecheck() {
            MemberV3 fresh = guest(1L, "fresh");
            MemberV3 stale = guest(2L, "stale");
            stale.markHandleStale(OffsetDateTime.now());
            MemberV3 released = guest(3L, "released");
            released.releaseHandle(OffsetDateTime.now());
            MemberV3 resynced = guest(4L, "old");
            resynced.markHandleStale(OffsetDateTime.now());
            resynced.syncHandle("new");

            assertThat(fresh.needsHandleRecheck()).isFalse();
            assertThat(stale.needsHandleRecheck()).isTrue();
            assertThat(released.needsHandleRecheck()).isTrue();
            assertThat(resynced.needsHandleRecheck()).as("다시 로그인해 핸들을 받으면 풀린다").isFalse();
        }

        @Test
        @DisplayName("isSameAccount()는 핸들이 아니라 solved.ac 계정 번호로 판정한다")
        void sameAccountByUserId() {
            MemberV3 member = guest(1L, "same_handle");

            assertThat(member.isSameAccount(new SolvedAcMemberInfo(1L, "renamed")))
                    .isTrue();
            assertThat(member.isSameAccount(new SolvedAcMemberInfo(2L, "same_handle")))
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("isOfficialAccount()")
    class OfficialAccount {

        @Test
        @DisplayName("설정한 solved.ac 계정 번호와 같으면 공식 계정이다")
        void matchesConfiguredId() {
            assertThat(guest(777L, "hiarc").isOfficialAccount(777L)).isTrue();
            assertThat(guest(778L, "hiarc").isOfficialAccount(777L)).isFalse();
        }

        @Test
        @DisplayName("설정이 비어 있으면 누구도 공식 계정이 아니다")
        void noneWhenUnset() {
            assertThat(guest(777L, "hiarc").isOfficialAccount(null)).isFalse();
        }
    }

    @Nested
    @DisplayName("의도 메서드")
    class IntentMethods {

        @Test
        @DisplayName("verifyEmail()은 이메일과 인증 시각을 함께 기록한다")
        void verifyEmailRecordsBoth() {
            MemberV3 member = guest(1L, "handle1");
            LocalDateTime before = LocalDateTime.now();

            member.verifyEmail("hiarc@g.hongik.ac.kr");

            assertThat(member.getEmail()).isEqualTo("hiarc@g.hongik.ac.kr");
            assertThat(member.getEmailVerifiedAt()).isNotNull().isAfterOrEqualTo(before);
        }
    }

    @Nested
    @DisplayName("languages / motivations CSV 처리")
    class CsvFields {

        /** public 생성 경로가 없으므로 게스트 생성 흐름으로 빈 회원을 만든다. */
        private MemberV3 emptyMember() {
            return guest(99L, "csv_handle");
        }

        /** DB에 저장된 원시 CSV 값을 시뮬레이션한다 (public 주입 경로 없음). */
        private MemberV3 memberWithRawLanguages(String raw) {
            MemberV3 member = emptyMember();
            ReflectionTestUtils.setField(member, "languages", raw);
            return member;
        }

        @Test
        @DisplayName("콤마 문자열을 리스트로 파싱한다")
        void parsesCsvToList() {
            assertThat(memberWithRawLanguages("Java, Python, C").getLanguagesList())
                    .containsExactly("Java", "Python", "C");
        }

        @Test
        @DisplayName("각 항목의 앞뒤 공백을 제거하고 빈 항목은 제외한다")
        void trimsAndDropsBlanks() {
            assertThat(memberWithRawLanguages("Java,  Python ,, C ,").getLanguagesList())
                    .containsExactly("Java", "Python", "C");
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
            MemberV3 member = emptyMember();

            member.updateSurvey(List.of("Java", "Kotlin"), null, List.of(), null);

            assertThat(member.getLanguages()).isEqualTo("Java, Kotlin");
            assertThat(member.getLanguagesList()).containsExactly("Java", "Kotlin");
        }

        @Test
        @DisplayName("동기(motivations)도 동일하게 CSV 왕복된다")
        void motivationsRoundTrip() {
            MemberV3 member = emptyMember();
            ReflectionTestUtils.setField(member, "motivations", "성장, 친목");

            assertThat(member.getMotivationsList()).containsExactly("성장", "친목");

            member.updateSurvey(List.of(), null, List.of("취업"), null);
            assertThat(member.getMotivations()).isEqualTo("취업");
        }

        @Test
        @DisplayName("빈 리스트를 지정하면 빈 문자열로 저장된다")
        void emptyListStoresEmptyString() {
            MemberV3 member = emptyMember();

            member.updateSurvey(List.of(), null, List.of(), null);

            assertThat(member.getLanguages()).isEmpty();
            assertThat(member.getLanguagesList()).isEmpty();
        }
    }
}
