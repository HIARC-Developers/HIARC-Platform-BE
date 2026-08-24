package com.hiarc.hiarc.global.linearsolve.support;

import java.util.Locale;
import org.springframework.util.StringUtils;

/**
 * 파트너 API 로 내보낼 수 있는 핸들인지 판정한다.
 *
 * <p>V14({@code V14__prefix_legacy_google_member_values.sql}) 가 {@code oauth_provider = 'GOOGLE'} 인 레거시 회원의
 * {@code linear_solve_handle} 앞에 {@value #LEGACY_GOOGLE_PREFIX} 를 붙였다. 그 값은 <b>LinearSolve 계정이 아니라
 * 중복 판정을 무력화하려고 만든 표식</b>이라 파트너 API 로 보내면 안 된다.
 *
 * <p>보내면 조용히 무시되는 게 아니라 <b>요청 전체가 거부된다.</b> 대괄호가 섞인 핸들은 조회 이전에 형식 검증에서 걸려
 * {@code 422 invalid_request} 가 되고, 같은 요청에 실린 정상 핸들까지 함께 실패한다 — 2026-08-23 에 레이팅 배치가
 * 15분마다 155명 청크를 통째로 잃던 원인이다. 명세서 §3.2 의 "일부 핸들이 없어도 전체를 실패시키지 않는다"는
 * <b>존재하지 않는</b> 핸들에 대한 약속이지 <b>형식이 깨진</b> 핸들에 대한 약속이 아니다.
 *
 * <p><b>접두사 한정으로만 거른다.</b> 명세서 v0.5.2 §02 는 핸들 문자셋을 규정하지 않아, 일반 문자 검증을 두면 정상
 * 핸들을 조용히 떨어뜨릴 위험이 있다.
 */
public final class LinearSolveHandles {

    /**
     * V14 가 붙인 레거시 표식. <b>SQL 리터럴과 글자까지 같아야 한다</b> — 한쪽만 바꾸면 걸러지지 않는다.
     *
     * <p>V14 는 대문자로 쓰지만 {@code RatingBatchScheduler} 가 핸들을 소문자로 정규화하므로 비교는 대소문자를 무시한다.
     */
    public static final String LEGACY_GOOGLE_PREFIX = "[GOOGLE]";

    private LinearSolveHandles() {}

    /** V14 가 접두사를 붙인 레거시 Google 회원의 핸들인가. {@code null}·공백은 {@code false} 다. */
    public static boolean isLegacyGooglePrefixed(String handle) {
        return StringUtils.hasText(handle) && handle.toUpperCase(Locale.ROOT).startsWith(LEGACY_GOOGLE_PREFIX);
    }

    /** 파트너 API 로 내보낼 수 있는 핸들인가. 비어 있지 않고 레거시 표식이 붙지 않은 값만 통과한다. */
    public static boolean isSyncable(String handle) {
        return StringUtils.hasText(handle) && !isLegacyGooglePrefixed(handle);
    }
}
