package com.hiarc.hiarc.global.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** JWT 토큰에서 추출한 정보로 만든 인증 사용자 */
@Getter
@RequiredArgsConstructor
public class UserPrincipal implements UserDetails {

    private final Long memberId;
    private final String handle;
    private final String memberRole; // ROLE_ADMIN, ROLE_REGULAR 등
    private final String adminRole; // ROLE_SUPER_ADMIN 등

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        // JwtAuthenticationFilter에서 "ROLE_" 접두사가 이미 추가된 상태
        authorities.add(new SimpleGrantedAuthority(memberRole));
        authorities.add(new SimpleGrantedAuthority(adminRole));
        return authorities;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return memberId.toString();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
