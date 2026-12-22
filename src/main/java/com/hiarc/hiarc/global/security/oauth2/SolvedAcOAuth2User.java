package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * 로그인 성공 핸들러가 {@link MemberPrincipal} 로 회원을 꺼내 JWT 를 발급하는 데만 쓰는 principal.
 * 요청 인가는 우리 JWT 의 {@code memberRole} 클레임으로 하므로 권한은 비워 둠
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

    /** 바뀌지 않는 solved.ac 계정 번호 사용. 핸들은 바뀔 수 있어 식별자로 쓰지 않음 */
    @Override
    public String getName() {
        return String.valueOf(member.getSolvedAcUserId());
    }

    /** 핸들은 다른 계정이 가져가면 null 이 될 수 있고({@code releaseHandle}) {@code Map.of} 는 null 을 받지 않으므로 그때는 제외 */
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
