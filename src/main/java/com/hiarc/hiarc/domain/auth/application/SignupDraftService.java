package com.hiarc.hiarc.domain.auth.application;

import com.hiarc.hiarc.domain.auth.dto.request.SignupDraftRequest;
import com.hiarc.hiarc.domain.auth.dto.response.SignupDraftResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.redis.SignupDraftRedisService;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 이메일 인증을 마치기 전에 이탈해도 이어서 작성할 수 있도록 제출 전 가입 폼을 보관·복원.
 * 회원은 solved.ac 로그인 시점에 이미 확정되므로 draft 는 memberId 로 식별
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

    /** 가입이 확정돼 역할을 다한 draft 삭제 */
    public void clear(Long memberId) {
        signupDraftRedisService.clear(memberId);
    }

    private String serialize(SignupDraftRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (JacksonException e) {
            log.error("가입 폼 draft 직렬화 실패", e);
            throw new GeneralException(ErrorStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /** 스키마가 바뀌어 읽지 못하는 draft 는 없는 것으로 취급. 예외를 던지면 가입 화면에 들어갈 수조차 없기 때문 */
    private SignupDraftRequest deserialize(String payload) {
        try {
            return objectMapper.readValue(payload, SignupDraftRequest.class);
        } catch (JacksonException e) {
            log.warn("가입 폼 draft 복원 실패 — 없는 것으로 취급한다: {}", e.getMessage());
            return null;
        }
    }

    private Long currentMemberId() {
        return memberUtil.getCurrentMemberIdOrThrow();
    }
}
