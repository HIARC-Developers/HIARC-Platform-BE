package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 학회 공식 계정 식별 정보.
 *
 * <p>판정 축은 solved.ac 계정 번호다(#196). 핸들은 바뀌거나 다른 회원에게 넘어갈 수 있어 쓰지 않는다. 판정 자체는 {@code
 * MemberV3.isOfficialAccount(Long)} 가 하고, 호출하는 쪽이 이 값을 넘긴다.
 *
 * <p>환경변수가 비어 있으면 {@code null} 로 묶이고, 공식 계정이 없는 것으로 본다. 기동은 막지 않는다.
 *
 * @param solvedAcUserId 공식 계정의 solved.ac 계정 번호({@code GET /api/v4/me} 의 {@code id})
 */
@ConfigurationProperties(prefix = "hiarc.official-account")
public record OfficialAccountProperties(Long solvedAcUserId) {}
