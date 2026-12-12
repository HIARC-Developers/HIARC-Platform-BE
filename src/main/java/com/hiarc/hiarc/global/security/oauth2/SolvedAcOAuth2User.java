package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * solved.ac 로그인 principal. 로그인 성공 핸들러가 {@link MemberPrincipal} 로 회원을 꺼내 JWT 를 발급하는 데만 쓴다.
 *
 * <p>권한은 비워 둔다. 요청 인가는 이 principal 이 아니라 우리 JWT 의 {@code memberRole} 클레임으로 한다.
 */
public class SolvedAcOAuth2User implements OAuth2User, MemberPrincipal {

    private final MemberV3 member;

    public SolvedAcOAuth2User(MemberV3 member) {
        this.member = member;
    }

    @Override
    public MemberV3 getMember() {
        return member;
    }

    /** 이름은 바뀌지 않는 solved.ac 계정 번호다. 핸들은 바뀔 수 있어 식별자로 쓰지 않는다. */
    @Override
    public String getName() {
        return String.valueOf(member.getSolvedAcUserId());
    }

    /** 핸들은 다른 계정이 가져가면 비어 있을 수 있어({@code releaseHandle}) 그때는 넣지 않는다. {@code Map.of} 는 null 을 받지 않는다. */
    @Override
    public Map<String, Object> getAttributes() {
        String handle = member.getHandle();
        return handle == null
                ? Map.of("id", member.getSolvedAcUserId())
                : Map.of("id", member.getSolvedAcUserId(), "handle", handle);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }
}
