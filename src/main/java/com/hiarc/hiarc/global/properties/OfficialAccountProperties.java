package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 핸들은 바뀌거나 다른 회원에게 넘어갈 수 있어 solved.ac 계정 번호로 판정({@code MemberV3.isOfficialAccount(Long)}).
 * 환경변수가 비어 있으면 {@code null} 이며 공식 계정이 없는 것으로 처리. 기동은 막지 않음
 *
 * @param solvedAcUserId 공식 계정의 solved.ac 계정 번호({@code GET /api/v4/me} 의 {@code id})
 */
@ConfigurationProperties(prefix = "hiarc.official-account")
public record OfficialAccountProperties(Long solvedAcUserId) {}
