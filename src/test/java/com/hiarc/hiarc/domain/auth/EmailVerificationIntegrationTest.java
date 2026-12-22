package com.hiarc.hiarc.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 코드 저장 방식이 아닌 HTTP 계약, 차단 규칙, {@code emailVerifiedAt} 기록을 검증.
 * Redis·메일 발송 목은 {@link IntegrationTestSupport} 에 있고 여기서는 스텁만 설정
 */
class EmailVerificationIntegrationTest extends IntegrationTestSupport {

    private static final String EMAIL = "hong@mail.hongik.ac.kr";
    private static final String SEND_URL = "/auth/email/verification-codes";
    private static final String VERIFY_URL = "/auth/email/verification-codes/verify";

    @Autowired
    private MemberV3Repository memberV3Repository;

    private MemberV3 member;

    @BeforeEach
    void setUp() {
        member = memberV3Repository.save(MemberFixture.guest(null));
        // 픽스처는 인증을 마친 상태라 인증 이전 상태로 되돌림
        ReflectionTestUtils.setField(member, "email", null);
        ReflectionTestUtils.setField(member, "emailVerifiedAt", null);

        given(emailVerificationRedisService.generateCode()).willReturn("123456");
        given(emailVerificationRedisService.isCoolingDown(any())).willReturn(false);
        given(emailVerificationRedisService.getDailyCount(any())).willReturn(0L);
        given(emailVerificationRedisService.increaseAttempt(any())).willReturn(1L);
    }

    private String sendBody(String email) {
        return "{\"email\":\"%s\"}".formatted(email);
    }

    private String verifyBody(String email, String code) {
        return "{\"email\":\"%s\",\"code\":\"%s\"}".formatted(email, code);
    }

    private MemberV3 reload() {
        return memberV3Repository.findById(member.getId()).orElseThrow();
    }

    @Test
    @DisplayName("발송 → 검증 해피패스: 202/200 이고 emailVerifiedAt 이 기록된다")
    void happyPath() throws Exception {
        mockMvc.perform(post(SEND_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendBody(EMAIL)))
                .andExpect(status().isAccepted());

        verify(emailVerificationRedisService).saveCode(member.getId(), EMAIL, "123456");
        verify(mailSender).send(eq(EMAIL), anyString(), anyString());

        given(emailVerificationRedisService.getCodeEntry(member.getId())).willReturn(Optional.of(EMAIL + ":123456"));

        mockMvc.perform(post(VERIFY_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(EMAIL, "123456")))
                .andExpect(status().isOk());

        MemberV3 verified = reload();
        assertThat(verified.getEmail()).isEqualTo(EMAIL);
        assertThat(verified.getEmailVerifiedAt()).isNotNull();
        verify(emailVerificationRedisService).clearCode(member.getId());
    }

    @Test
    @DisplayName("허용되지 않은 도메인은 400 AUTH4011 이고 메일을 보내지 않는다")
    void rejectsDisallowedDomain() throws Exception {
        mockMvc.perform(post(SEND_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendBody("hong@hongik.ac.kr")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH4011"));

        verify(mailSender, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("이메일 형식 자체가 틀리면 400 (bean validation)")
    void rejectsMalformedEmail() throws Exception {
        mockMvc.perform(post(SEND_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendBody("not-an-email")))
                .andExpect(status().isBadRequest());

        verify(mailSender, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("코드가 다르면 400 AUTH4013 이고 인증 상태가 바뀌지 않는다")
    void rejectsMismatchedCode() throws Exception {
        given(emailVerificationRedisService.getCodeEntry(member.getId())).willReturn(Optional.of(EMAIL + ":123456"));

        mockMvc.perform(post(VERIFY_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(EMAIL, "999999")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH4013"));

        assertThat(reload().getEmailVerifiedAt()).isNull();
    }

    @Test
    @DisplayName("시도 5회를 넘기면 400 AUTH4014 이고 코드가 무효화된다")
    void blocksAfterFiveAttempts() throws Exception {
        given(emailVerificationRedisService.getCodeEntry(member.getId())).willReturn(Optional.of(EMAIL + ":123456"));
        given(emailVerificationRedisService.increaseAttempt(member.getId())).willReturn(6L);

        mockMvc.perform(post(VERIFY_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(EMAIL, "123456")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH4014"));

        verify(emailVerificationRedisService).clearCode(member.getId());
        assertThat(reload().getEmailVerifiedAt()).isNull();
    }

    @Test
    @DisplayName("코드가 없거나 만료되었으면 400 AUTH4012")
    void rejectsMissingOrExpiredCode() throws Exception {
        given(emailVerificationRedisService.getCodeEntry(member.getId())).willReturn(Optional.empty());

        mockMvc.perform(post(VERIFY_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(EMAIL, "123456")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH4012"));

        assertThat(reload().getEmailVerifiedAt()).isNull();
    }

    @Test
    @DisplayName("재발송 쿨다운 중이면 429 AUTH4015")
    void rejectsDuringCooldown() throws Exception {
        given(emailVerificationRedisService.isCoolingDown(member.getId())).willReturn(true);

        mockMvc.perform(post(SEND_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendBody(EMAIL)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("AUTH4015"));
    }

    @Test
    @DisplayName("다른 회원이 쓰는 이메일이면 409 AUTH4017")
    void rejectsEmailOwnedByOthers() throws Exception {
        MemberV3 other = memberV3Repository.save(MemberFixture.guest(null));
        other.verifyEmail(EMAIL);
        memberV3Repository.flush();

        mockMvc.perform(post(SEND_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendBody(EMAIL)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH4017"));

        verify(mailSender, never()).send(anyString(), anyString(), anyString());
    }
}
