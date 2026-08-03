package com.hiarc.hiarc.domain.auth.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.domain.auth.dto.request.SignupDraftRequest;
import com.hiarc.hiarc.domain.auth.dto.response.SignupDraftResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.redis.SignupDraftRedisService;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 제출 전 가입 폼을 보관·복원한다.
 *
 * <p>이메일 인증을 마치기 전에 이탈해도 입력값이 남아 있어야 이어서 진행할 수 있다. 회원 신원은 이미 OIDC 로그인 시점에 확정되므로({@code
 * MemberService#fetchOrCreateFromOidc}) draft 는 memberId 로 식별한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignupDraftService {

    private final SignupDraftRedisService signupDraftRedisService;
    private final MemberUtil memberUtil;
    private final ObjectMapper objectMapper;

    public void save(SignupDraftRequest request) {
        signupDraftRedisService.save(currentMemberId(), serialize(request));
    }

    public SignupDraftResponse find() {
        return signupDraftRedisService
                .find(currentMemberId())
                .map(this::deserialize)
                .map(SignupDraftResponse::of)
                .orElseGet(SignupDraftResponse::empty);
    }

    public void clear() {
        signupDraftRedisService.clear(currentMemberId());
    }

    public boolean exists(Long memberId) {
        return signupDraftRedisService.exists(memberId);
    }

    /** 가입이 확정되면 draft 는 역할을 다한다. */
    public void clear(Long memberId) {
        signupDraftRedisService.clear(memberId);
    }

    private String serialize(SignupDraftRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (JsonProcessingException e) {
            log.error("가입 폼 draft 직렬화 실패", e);
            throw new GeneralException(ErrorStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 스키마가 바뀌어 예전 draft 를 읽지 못하면 <b>없는 것으로 취급</b>한다.
     *
     * <p>여기서 예외를 던지면 사용자는 가입 화면 자체에 들어가지 못한다. 폼을 다시 채우게 하는 편이 낫다.
     */
    private SignupDraftRequest deserialize(String payload) {
        try {
            return objectMapper.readValue(payload, SignupDraftRequest.class);
        } catch (JsonProcessingException e) {
            log.warn("가입 폼 draft 복원 실패 — 없는 것으로 취급한다: {}", e.getMessage());
            return null;
        }
    }

    private Long currentMemberId() {
        return memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));
    }
}
