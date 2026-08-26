package com.hiarc.hiarc.domain.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.auth.dto.request.SignupDraftRequest;
import com.hiarc.hiarc.domain.auth.dto.response.SignupDraftResponse;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.redis.SignupDraftRedisService;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.ObjectMapper;

/**
 * {@link SignupDraftService} 단위 테스트.
 *
 * <p>핵심은 <b>부분 입력이 그대로 왕복하는가</b>다 — 이메일 인증 전에 이탈한 사용자가 이어서 작성할 수 있어야 하므로, 필수값이 비어 있어도 저장·복원이 성립해야 한다.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SignupDraftServiceTest {

    private static final Long MEMBER_ID = 42L;

    @Mock
    private SignupDraftRedisService signupDraftRedisService;

    @Mock
    private MemberUtil memberUtil;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private SignupDraftService service;

    @BeforeEach
    void setUp() {
        service = new SignupDraftService(signupDraftRedisService, memberUtil, objectMapper);
        given(memberUtil.getCurrentMemberIdOrThrow()).willReturn(MEMBER_ID);
    }

    private SignupDraftRequest partialDraft() {
        // 이름과 학번만 채운 작성 중 상태 — SignupRequest 라면 검증에서 걸릴 값이다.
        return new SignupDraftRequest("홍길동", null, "C123456", null, null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("필수값이 비어 있어도 부분 입력을 저장한다")
    void savesPartialDraft() {
        service.save(partialDraft());

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(signupDraftRedisService).save(org.mockito.ArgumentMatchers.eq(MEMBER_ID), payload.capture());
        assertThat(payload.getValue()).contains("홍길동").contains("C123456");
    }

    @Test
    @DisplayName("저장한 폼을 그대로 복원한다")
    void findsStoredDraft() throws Exception {
        SignupDraftRequest saved = new SignupDraftRequest(
                "홍길동",
                "010-1234-5678",
                "C123456",
                "컴퓨터공학과",
                false,
                Grade.FRESHMAN,
                AbsenceStatus.ENROLLED,
                List.of("Java"),
                "중급",
                List.of("알고리즘"),
                "스터디");
        given(signupDraftRedisService.find(MEMBER_ID)).willReturn(Optional.of(objectMapper.writeValueAsString(saved)));

        SignupDraftResponse response = service.find();

        assertThat(response.exists()).isTrue();
        assertThat(response.draft()).isEqualTo(saved);
    }

    @Test
    @DisplayName("저장된 폼이 없으면 exists=false 로 응답한다")
    void findsNothingWhenAbsent() {
        given(signupDraftRedisService.find(MEMBER_ID)).willReturn(Optional.empty());

        SignupDraftResponse response = service.find();

        assertThat(response.exists()).isFalse();
        assertThat(response.draft()).isNull();
    }

    @Test
    @DisplayName("복원할 수 없는 payload 는 없는 것으로 취급한다 — 가입 화면 진입을 막지 않는다")
    void treatsUnreadablePayloadAsAbsent() {
        given(signupDraftRedisService.find(MEMBER_ID)).willReturn(Optional.of("{not-json"));

        SignupDraftResponse response = service.find();

        assertThat(response.exists()).isFalse();
    }

    @Test
    @DisplayName("로그인 정보가 없으면 JWT_TOKEN_MISSING")
    void requiresAuthentication() {
        given(memberUtil.getCurrentMemberIdOrThrow()).willThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

        assertThatThrownBy(() -> service.find())
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
    }

    @Test
    @DisplayName("clear 는 현재 회원의 draft 를 지운다")
    void clearsCurrentMemberDraft() {
        service.clear();

        verify(signupDraftRedisService).clear(MEMBER_ID);
    }
}
