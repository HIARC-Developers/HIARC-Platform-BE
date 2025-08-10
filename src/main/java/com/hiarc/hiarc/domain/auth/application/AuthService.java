package com.hiarc.hiarc.domain.auth.application;

import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import com.hiarc.hiarc.global.util.MemberUtil;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final JwtProvider jwtProvider;
    private final JwtService jwtService;
    private final CookieProvider cookieProvider;
    private final MemberRepository memberRepository;
    private final MemberUtil memberUtil;

    @Transactional
    public void signup(SignupRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member member =
                memberRepository.findById(currentMemberId).orElseThrow(() -> new RuntimeException("Member not found"));

        if (member.getMemberRole() != MemberRole.GUEST) {
            throw new RuntimeException("이미 서비스 회원입니다.");
        }

        member.updateMemberRole(MemberRole.ASSOCIATE);

        // TODO: 학번 중복 검사
        // 백준 핸들 검사
        member.updateMemberInfo(
                request.name(),
                request.phoneAddress(),
                request.studentId(),
                request.department(),
                request.isDoubleMajor(),
                request.grade(),
                request.absenceStatus(),
                request.bojHandle(),
                Rating.createEmptyRating());

        member.completeSignup();
    }

    @Transactional(readOnly = true)
    public MyInfoResponse getMyInfo() {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member member =
                memberRepository.findById(currentMemberId).orElseThrow(() -> new RuntimeException("Member not found"));
        return MyInfoResponse.of(member);
    }

    public void refreshJwtAndRotate(Cookie refreshTokenCookie, HttpServletResponse response) {
        // RT 만료되었는지 판단하기, 만료 또는 변조시 Exception
        String refreshToken = refreshTokenCookie.getValue();
        Long memberId = Long.valueOf(jwtService.getClaimsFromToken(refreshToken).getSubject());

        // 존재하지 않는 Member이면 Exception
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

        // request cookie의 RT와 Redis의 RT 대조
        if (!jwtService.isRefreshTokenValid(member, refreshToken)) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }

        // AT 발급
        String newAccessToken = jwtService.createAccessToken(member);

        // RT 발급 및 redis 저장
        String newRefreshToken = jwtService.createRefreshToken(member);

        // AT, RT Cookie 설정
        ResponseCookie newAccessTokenCookie = cookieProvider.generateAccessTokenCookie(newAccessToken);
        response.addHeader(HttpHeaders.SET_COOKIE, newAccessTokenCookie.toString());

        ResponseCookie newRefreshTokenCookie = cookieProvider.generateRefreshTokenCookie(newRefreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE, newRefreshTokenCookie.toString());
    }

    // 로직 개선 필요.
    // 만일 logout 요청에서 AT 없을 시, 토큰 갱신, 다시 로그아웃 요청 (비효율)
    // 로그아웃은 어차피 토큰 탈취자가 주인의 AT 만료시키는 것도 불가능하고, 다시 재발급 하는것도 아니므로 RT만 있어도 가능해야 함.
    // 지금도 AT 만료 시킬수 있긴 하지만, 통일성 위해서 그냥 로직을 이렇게 짬.
    public void logout(Cookie accessTokenCookie, Cookie refreshTokenCookie, HttpServletResponse response) {
        // RT 만료되었는지 판단하기, 만료 또는 변조시 Exception
        String refreshToken = refreshTokenCookie.getValue();
        Long memberId = Long.valueOf(jwtService.getClaimsFromToken(refreshToken).getSubject());

        // 존재하지 않는 Member이면 Exception
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

        // request cookie의 RT와 Redis의 RT 대조
        if (!jwtService.isRefreshTokenValid(member, refreshToken)) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }

        // AT Cookie 만료시키기
        ResponseCookie expiredAccessTokenCookie = cookieProvider.generateExpiredCookie(accessTokenCookie);
        response.addHeader(HttpHeaders.SET_COOKIE, expiredAccessTokenCookie.toString());

        // RT Cookie 만료시키기
        ResponseCookie expiredRefreshTokenCookie = cookieProvider.generateExpiredCookie(refreshTokenCookie);
        response.addHeader(HttpHeaders.SET_COOKIE, expiredAccessTokenCookie.toString());

        // redis에서 RT 삭제하기
        jwtService.deleteRefreshTokenFromRedis(member);
    }
}
