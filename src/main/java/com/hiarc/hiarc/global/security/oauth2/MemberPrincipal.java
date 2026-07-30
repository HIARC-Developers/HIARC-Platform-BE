package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.Member;

/**
 * 인증 principal 이 우리 {@link Member} 를 들고 있음을 표현하는 계약.
 *
 * <p>성공 핸들러가 {@code CustomOAuth2User}/{@code CustomOidcUser} 같은 구체 타입으로 캐스팅하면 scope 에 {@code openid} 를
 * 넣는 순간 principal 타입이 바뀌어 ClassCastException 이 난다. 이 인터페이스로만 좁혀 캐스팅한다.
 */
public interface MemberPrincipal {

    Member getMember();
}
