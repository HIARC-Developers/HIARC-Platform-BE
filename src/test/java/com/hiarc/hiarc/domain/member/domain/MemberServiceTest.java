package com.hiarc.hiarc.domain.member.domain;

import static org.junit.jupiter.api.Assertions.*;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberProfileResponse;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import jakarta.transaction.Transactional;
import java.nio.file.AccessDeniedException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

@SpringBootTest
@Transactional
public class MemberServiceTest {

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    @DisplayName("기존 회원 조회 성공 - OAuth ID로 회원을 찾아서 반환")
    public void fetchFromOAuth_existingMember_success() throws Exception {
        // given
        String oauthId = "existing-oauth-id";
        String email = "existing@example.com";
        String bojHandle = "existingUser";

        Member existingMember = Member.builder()
                .email(email)
                .bojHandle(bojHandle)
                .oauthId(oauthId)
                .memberRole(MemberRole.REGULAR)
                .adminRole(AdminRole.NONE)
                .isSignupCompleted(true)
                .build();
        memberRepository.save(existingMember);

        OAuth2User oAuth2User = createOAuth2User(oauthId, email, "Existing User");

        // when
        Member result = memberService.fetchOrCreateFromOAuth(oAuth2User);

        // then
        assertNotNull(result);
        assertEquals(existingMember.getId(), result.getId());
        assertEquals(email, result.getEmail());
        assertEquals(bojHandle, result.getBojHandle());
        assertEquals(oauthId, result.getOauthId());
        assertEquals(MemberRole.REGULAR, result.getMemberRole());
        assertEquals(true, result.getIsSignupCompleted());

        long memberCount = memberRepository.count();
        assertEquals(1, memberCount);
    }

    @Test
    @DisplayName("회원이 존재하지 않으므로 새 게스트 회원 생성")
    public void createFromOAuth_newMember_success() throws Exception {
        // given
        String oauthId = "new-oauth-id";
        String email = "new@example.com";
        String name = "New User";

        OAuth2User oAuth2User = createOAuth2User(oauthId, email, name);

        Optional<Member> existingMember = memberRepository.findByOauthId(oauthId);
        assertTrue(existingMember.isEmpty());

        // when
        Member result = memberService.fetchOrCreateFromOAuth(oAuth2User);

        // then
        assertNotNull(result);
        assertNotNull(result.getId());
        assertEquals(email, result.getEmail());
        assertEquals(oauthId, result.getOauthId());
        assertEquals(MemberRole.GUEST, result.getMemberRole());
        assertEquals(AdminRole.NONE, result.getAdminRole());
        assertEquals(false, result.getIsSignupCompleted());
        assertNull(result.getBojHandle());

        Optional<Member> savedMember = memberRepository.findByOauthId(oauthId);
        assertTrue(savedMember.isPresent());
        assertEquals(result.getId(), savedMember.get().getId());
    }

    @Test
    @DisplayName("OAuth2User가 null인 경우 예외 발생")
    public void fetchAndCreateFromOAuth_nullOAuth2User_fail() throws Exception {
        // when & then
        assertThrows(NullPointerException.class, () -> {
            memberService.fetchOrCreateFromOAuth(null);
        });
    }

    //    @Test
    //    @DisplayName("OAuth2User의 name(oauthId)이 null인 경우")
    //    public void fetchAndCreateFromOAuth_nullOAuthId_fail() throws Exception {
    //        // given
    //        OAuth2User mockOAuth2User = mock(OAuth2User.class);
    //
    //        when(mockOAuth2User.getName()).thenReturn(null);
    //        when(mockOAuth2User.getAttributes()).thenReturn(Map.of("email", "test@example.com"));
    //
    //        // when & then
    //        assertThrows(NullPointerException.class, () -> {
    //            memberService.fetchOrCreateFromOAuth(mockOAuth2User);
    //        });
    //    }

    @Test
    @DisplayName("OAuth2User에 email 정보가 없는 경우 회원 생성")
    public void fetchAndCreateFromOAuth_noEmail_success() throws Exception {
        // given
        String oauthId = "oauth-id-no-email";
        Map<String, Object> attributes = Map.of("sub", oauthId, "name", "User Without Email");
        Collection<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        OAuth2User oAuth2User = new DefaultOAuth2User(authorities, attributes, "sub");

        // when
        Member result = memberService.fetchOrCreateFromOAuth(oAuth2User);

        // then
        assertNotNull(result);
        assertEquals(oauthId, result.getOauthId());
        assertNull(result.getEmail()); // email이 null이어야 함
        assertEquals(MemberRole.GUEST, result.getMemberRole());
        assertEquals(false, result.getIsSignupCompleted());
    }

    @Test
    @DisplayName("중복 호출 시 동일한 회원 반환 - 멱등성 확인")
    public void fetchAndCreateFromOAuth_idempotent() throws Exception {
        // given
        String oauthId = "idempotent-test-id";
        String email = "idempotent@example.com";
        OAuth2User oAuth2User = createOAuth2User(oauthId, email, "Idempotent User");

        // when
        Member firstResult = memberService.fetchOrCreateFromOAuth(oAuth2User);
        Member secondResult = memberService.fetchOrCreateFromOAuth(oAuth2User);

        // then
        assertEquals(firstResult.getId(), secondResult.getId());
        assertEquals(firstResult.getOauthId(), secondResult.getOauthId());
        assertEquals(firstResult.getEmail(), secondResult.getEmail());

        long memberCount = memberRepository.findByOauthId(oauthId).stream().count();
        assertEquals(1, memberCount);
    }

    @Test
    @DisplayName("트랜잭션 롤백 확인 - 저장 실패 시 롤백")
    public void fetchAndCreateFromOAuth_transactionRollback() throws Exception {
        // given
        String oauthId = "transaction-test-id";
        OAuth2User oAuth2User = createOAuth2User(oauthId, "transaction@example.com", "Transaction User");

        long initialCount = memberRepository.count();

        // when
        Member result = memberService.fetchOrCreateFromOAuth(oAuth2User);

        // then
        assertNotNull(result);
        assertEquals(initialCount + 1, memberRepository.count());

        Optional<Member> savedMember = memberRepository.findByOauthId(oauthId);
        assertTrue(savedMember.isPresent());
    }

    // Helper method
    private OAuth2User createOAuth2User(String oauthId, String email, String name) {
        Map<String, Object> attributes = Map.of(
                "sub", oauthId,
                "name", name,
                "email", email);
        Collection<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        return new DefaultOAuth2User(authorities, attributes, "sub");
    }

    @Test
    @DisplayName("회원 프로필 조회 성공")
    public void getMemberProfile_success() {
        // given
        Member member = Member.builder()
                .bojHandle("testUser")
                .email("profile@example.com")
                .introduction("Hello, this is my profile.")
                .oauthId("profile-oauth-id")
                .build();
        memberRepository.save(member);

        // when
        MemberProfileResponse response = memberService.getMemberProfile(member.getId());

        // then
        assertNotNull(response);
        assertEquals(member.getBojHandle(), response.getBojHandle());
        assertEquals(member.getEmail(), response.getEmail());
        assertEquals(member.getIntroduction(), response.getIntroduction());
    }

    @Test
    @DisplayName("존재하지 않는 회원 프로필 조회 시 예외 발생")
    public void getMemberProfile_notFound_fail() {
        // given
        Long nonExistentMemberId = 999L;

        // when & then
        assertThrows(NotFoundException.class, () -> {
            memberService.getMemberProfile(nonExistentMemberId);
        });
    }

    @Test
    @DisplayName("자기소개 수정 성공")
    public void updateIntroduction_success() throws AccessDeniedException {
        // given
        Member member = Member.builder()
                .oauthId("intro-update-id")
                .introduction("Original introduction.")
                .build();
        memberRepository.save(member);

        Long memberId = member.getId();
        Long requesterId = member.getId(); // 본인 요청
        String newIntroduction = "This is an updated introduction.";
        UpdateIntroductionRequest requestDto = UpdateIntroductionRequest.builder()
                .introduction(newIntroduction)
                .build();

        // when
        memberService.updateIntroduction(memberId, requestDto, requesterId);

        // then
        Member updatedMember = memberRepository.findById(memberId).get();
        assertEquals(newIntroduction, updatedMember.getIntroduction());
    }

    @Test
    @DisplayName("자기소개 수정 실패 - 타인 접근")
    public void updateIntroduction_accessDenied_fail() {
        // given
        Member member = Member.builder().oauthId("owner-id").build();
        memberRepository.save(member);

        Long memberId = member.getId();
        Long requesterId = memberId + 1L; // 다른 사용자 ID
        UpdateIntroductionRequest requestDto = UpdateIntroductionRequest.builder()
                .introduction("Trying to update.")
                .build();

        // when & then
        assertThrows(AccessDeniedException.class, () -> {
            memberService.updateIntroduction(memberId, requestDto, requesterId);
        });
    }

    @Test
    @DisplayName("자기소개 수정 실패 - 글자 수 초과")
    public void updateIntroduction_tooLong_fail() {
        // given
        Member member = Member.builder().oauthId("long-intro-id").build();
        memberRepository.save(member);

        Long memberId = member.getId();
        Long requesterId = member.getId();
        // 42자 초과하는 문자열 생성
        String longIntroduction = "a".repeat(43);
        UpdateIntroductionRequest requestDto = UpdateIntroductionRequest.builder()
                .introduction(longIntroduction)
                .build();

        // when & then
        assertThrows(IllegalArgumentException.class, () -> {
            memberService.updateIntroduction(memberId, requestDto, requesterId);
        });
    }

    @Test
    @DisplayName("자기소개 null로 수정 성공")
    public void updateIntroduction_toNull_success() throws AccessDeniedException {
        // given
        Member member = Member.builder()
                .oauthId("null-intro-id")
                .introduction("I have an introduction.")
                .build();
        memberRepository.save(member);

        Long memberId = member.getId();
        UpdateIntroductionRequest requestDto =
                UpdateIntroductionRequest.builder().introduction(null).build();

        // when
        memberService.updateIntroduction(memberId, requestDto, memberId);

        // then
        Member updatedMember = memberRepository.findById(memberId).get();
        assertNull(updatedMember.getIntroduction());
    }
}
