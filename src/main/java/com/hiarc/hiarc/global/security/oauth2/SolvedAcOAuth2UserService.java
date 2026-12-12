package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.application.MemberV3Service;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.global.solvedac.SolvedAcAccount;
import com.hiarc.hiarc.global.solvedac.SolvedAcFacade;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

/**
 * solved.ac 로그인의 사용자 정보 단계. 토큰 교환 직후 {@code GET /api/v4/me} 로 계정 번호와 핸들을 받아 회원을 정한다.
 *
 * <p>solved.ac 는 OIDC 가 아니어서 id_token 이 없고, {@code /me} 에도 사용자 토큰과 함께 앱 헤더 두 개를 요구한다. 그래서 Spring 기본
 * {@code DefaultOAuth2UserService} 대신 {@link SolvedAcFacade} 로 부른다. registration 의 {@code user-info-uri} 는 이 클래스가
 * 쓰지 않는다.
 *
 * <p>사용자 토큰은 이 호출에만 쓰고 DB, Redis, 로그 어디에도 남기지 않는다. 로그인 필터가 토큰을 보관하지 않도록 {@link
 * DiscardingOAuth2AuthorizedClientRepository} 를 함께 쓴다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SolvedAcOAuth2UserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    /** RFC 6749 계열에서 Spring Security 가 사용자 정보 실패에 쓰는 오류 코드와 같다. */
    static final String INVALID_USER_INFO_RESPONSE = "invalid_user_info_response";

    /** 같은 계정이나 같은 핸들의 로그인이 동시에 들어와 유니크 인덱스에 걸렸을 때의 오류 코드. */
    static final String MEMBER_CONFLICT = "member_conflict";

    private final SolvedAcFacade solvedAcFacade;
    private final MemberV3Service memberV3Service;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        SolvedAcAccount account = fetchAccount(userRequest);
        return new SolvedAcOAuth2User(resolveMember(account));
    }

    /**
     * 같은 계정의 첫 로그인이 동시에 두 번 들어오거나(탭 두 개) 두 계정이 같은 핸들을 동시에 가져가면 {@code member_v3} 유니크 인덱스에 걸린다.
     * 이때도 500 이 아니라 로그인 실패({@code /login?error})로 보내 다시 로그인하게 한다. 다시 시도하면 먼저 커밋된 행을 찾는다.
     */
    private MemberV3 resolveMember(SolvedAcAccount account) {
        try {
            return memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(account.id(), account.handle()));
        } catch (DataIntegrityViolationException e) {
            log.warn("solved.ac 로그인 중 회원 저장 충돌: {}", e.getClass().getSimpleName());
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(MEMBER_CONFLICT, "동시에 들어온 로그인과 겹쳤습니다. 다시 로그인해 주세요.", null), e);
        }
    }

    /**
     * solved.ac 호출 실패는 로그인 실패로 바꾼다. {@code OAuth2UserService} 계약상 {@link OAuth2AuthenticationException} 이어야
     * 로그인 필터의 실패 처리로 넘어간다. 다른 예외는 필터 밖으로 새어 500 이 된다.
     */
    private SolvedAcAccount fetchAccount(OAuth2UserRequest userRequest) {
        try {
            return solvedAcFacade.fetchMe(userRequest.getAccessToken().getTokenValue());
        } catch (SolvedAcException e) {
            log.warn("solved.ac 로그인 중 /me 조회 실패: {}", e.getClass().getSimpleName());
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(INVALID_USER_INFO_RESPONSE, "solved.ac 계정 정보를 가져오지 못했습니다.", null), e);
        }
    }
}
