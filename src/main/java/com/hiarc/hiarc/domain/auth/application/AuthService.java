package com.hiarc.hiarc.domain.auth.application;

import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.auth.dto.response.BojHandleValidationResponse;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.service.MemberRolePolicy;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import com.hiarc.hiarc.global.solvedac.SolvedAcService;
import com.hiarc.hiarc.global.util.MemberUtil;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final JwtProvider jwtProvider;
    private final JwtService jwtService;
    private final CookieProvider cookieProvider;
    private final MemberRepository memberRepository;
    private final MemberUtil memberUtil;
    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SolvedAcService solvedAcService;
    private final MemberRolePolicy memberRolePolicy;

    @Transactional(readOnly = true)
    public BojHandleValidationResponse validateHandle(BojHandleValidationRequest request) {
        String bojHandle = request.bojHandle();

        try {
            solvedAcService.validateHandle(bojHandle);
        } catch (HttpClientErrorException.NotFound e) {
            return BojHandleValidationResponse.notFound();
        } catch (GeneralException e) {
            return BojHandleValidationResponse.notHongik();
        }

        Optional<Member> memberOptional = memberRepository.findByBojHandle(bojHandle);
        if (memberOptional.isPresent()) {
            Member member = memberOptional.get();
            Long currentMemberId = memberUtil.getCurrentMemberId().orElse(null);
            if (!member.getId().equals(currentMemberId)) {
                return BojHandleValidationResponse.duplicated();
            }
        }

        return BojHandleValidationResponse.success();
    }

    @Transactional
    public RecruitmentApplyResponse signup(SignupRequest request) {
        Semester currentRecruitingSemester = semesterQueryService
                .getCurrentRecruitingSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS));

        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (semesterMemberRepository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_ALREADY_APPLIED);
        }

        Member studentIdMember =
                memberRepository.findByStudentId(request.studentId()).orElse(null);
        if (studentIdMember != null && studentIdMember != currentMember) {
            throw new GeneralException(ErrorStatus.STUDENTID_CONFLICT);
        }

        try {
            solvedAcService.validateHandle(request.bojHandle());
        } catch (HttpClientErrorException.NotFound e) {
            throw new GeneralException(ErrorStatus.BOJ_USER_NOT_FOUND);
        } catch (GeneralException e) {
            throw new GeneralException(ErrorStatus.BOJ_USER_HAS_NO_ORGANIZATION);
        }

        Member bojHandleMember =
                memberRepository.findByBojHandle(request.bojHandle()).orElse(null);
        if (bojHandleMember != null && bojHandleMember != currentMember) {
            throw new GeneralException(ErrorStatus.BOJ_HANDLE_DUPLICATED);
        }

        if (!request.languages().isEmpty()
                && (request.languageLevel() == null || request.languageLevel().isBlank())) {
            throw new GeneralException(ErrorStatus.EMPTY_LANGUAGE_LEVEL);
        }

        currentMember.updateMemberInfo(
                request.name(),
                request.phoneAddress(),
                request.studentId(),
                request.department(),
                request.isDoubleMajor(),
                request.grade(),
                request.absenceStatus(),
                request.bojHandle(),
                request.languages(), // List<String> 그대로 전달
                request.languageLevel(), // String 그대로 전달
                request.motivations(), // List<String> 그대로 전달
                request.expectedActivity());

        SemesterMember semesterMember;
        if (currentMember.getAbsenceStatus() == AbsenceStatus.MILITARY_LEAVE) {
            // 군휴학은 자동 승인 — 사용자가 응답에서 즉시 결과를 봐야 하는 동기 흐름이라 이벤트화하지 않되(EVENT.md 예외 5),
            // 등급 파생 규칙만은 MemberRolePolicy 경유로 통일한다.
            semesterMember = SemesterMember.createApprovedSemesterMember(currentRecruitingSemester, currentMember);
            currentMember.updateMemberRole(
                    memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus()));
        } else {
            semesterMember = SemesterMember.createPendingSemesterMember(currentRecruitingSemester, currentMember);
        }

        semesterMemberRepository.save(semesterMember);
        currentMember.completeSignup();

        return new RecruitmentApplyResponse(
                currentMember.getAbsenceStatus() == AbsenceStatus.MILITARY_LEAVE
                        ? currentRecruitingSemester.getRecruitment().getMilitaryDescription()
                        : currentRecruitingSemester.getRecruitment().getGeneralDescription(),
                currentRecruitingSemester.getRecruitment().getGreetingDescription());
    }

    @Transactional(readOnly = true)
    public MyInfoResponse getMyInfo() {
        Member currentMember =
                memberUtil.getCurrentMember().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Semester currentSemester = semesterQueryService.getCurrentSemester().orElse(null);

        SemesterMember semesterMember = semesterMemberRepository
                .findBySemesterAndMember(currentSemester, currentMember)
                .orElse(null);

        return MyInfoResponse.of(currentMember, semesterMember);
    }

    public void refreshJwtAndRotate(Cookie refreshTokenCookie, HttpServletResponse response) {
        // RT 만료되었는지 판단하기, 만료 또는 변조시 Exception
        if (refreshTokenCookie == null) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
        String refreshToken = refreshTokenCookie.getValue();
        Long memberId = Long.valueOf(jwtService.getClaimsFromToken(refreshToken).getSubject());

        // 존재하지 않는 Member이면 Exception
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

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

    public void logout(Cookie refreshTokenCookie, HttpServletResponse response) {
        try {
            // RT 토큰 검증 시도 (실패해도 로그아웃은 진행)
            String refreshToken = refreshTokenCookie.getValue();
            Long memberId =
                    Long.valueOf(jwtService.getClaimsFromToken(refreshToken).getSubject());
            Member member = memberRepository.findById(memberId).orElse(null);

            // Redis 토큰이 유효하면 삭제
            if (member != null && jwtService.isRefreshTokenValid(member, refreshToken)) {
                jwtService.deleteRefreshTokenFromRedis(member);
            }
        } catch (Exception e) {
            // 토큰 검증 실패해도 로그아웃은 진행
            // 로깅 추가
        }

        ResponseCookie expiredAccessCookie = cookieProvider.generateExpiredAccessTokenCookie();
        ResponseCookie expiredRefreshCookie = cookieProvider.generateExpiredRefreshTokenCookie();

        response.addHeader(HttpHeaders.SET_COOKIE, expiredAccessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, expiredRefreshCookie.toString());
    }
}
