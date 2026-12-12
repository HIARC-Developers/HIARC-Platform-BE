package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.MemberV3;

/**
 * 인증 principal 이 우리 {@link MemberV3} 를 들고 있음을 표현하는 계약.
 *
 * <p>성공 핸들러는 {@link SolvedAcOAuth2User} 같은 구체 타입이 아니라 이 인터페이스로만 좁혀 캐스팅한다. 로그인 방식이 바뀌어 principal
 * 타입이 달라져도 핸들러는 그대로 둔다.
 */
public interface MemberPrincipal {

    MemberV3 getMember();
}
