package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.MemberV3;

/**
 * 성공 핸들러는 {@link SolvedAcOAuth2User} 같은 구체 타입이 아니라 이 인터페이스로만 캐스팅.
 * 로그인 방식이 바뀌어 principal 타입이 달라져도 핸들러를 그대로 두기 위한 계약
 */
public interface MemberPrincipal {

    MemberV3 getMember();
}
