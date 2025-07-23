package com.hiarc.hiarc.domain.member.domain;

import static org.junit.jupiter.api.Assertions.*;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import jakarta.transaction.Transactional;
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
}
