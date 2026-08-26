package com.hiarc.hiarc.domain.auth.application;

import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.service.MemberRolePolicy;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import com.hiarc.hiarc.global.util.MemberUtil;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Comparator;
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
    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberRepository semesterMemberRepository;
    private final MemberRolePolicy memberRolePolicy;
    private final SignupDraftService signupDraftService;
    private final SemesterMemberApprovalPublisher approvalPublisher;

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

        // 홍익대 이메일 인증이 solved.ac 소속 검증을 대신한다 — 미인증 상태의 가입은 여기서 끊는다.
        // (회원 로딩 이후가 가장 이른 시점이라 학기 조회 바로 다음 자리에 둔다)
        if (currentMember.getEmailVerifiedAt() == null) {
            throw new GeneralException(ErrorStatus.EMAIL_NOT_VERIFIED);
        }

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

        // solved.ac 핸들 검증·중복 확인은 없다 — 핸들은 사용자 입력이 아니라 OIDC 로그인에서 확정되며,
        // (oauth_provider, oauth_id) 유니크와 핸들 재바인딩 규칙(MemberService §3.3)이 중복을 막는다.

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
        // 군휴학 자동 승인도 학회원 승인이라 LinearSolve 팀 가입 대상이다. EVENT.md 예외 5 는 "SemesterMember 생성 자체를
        // 동기로 두라"는 뜻이고, 여기서 얹는 것은 응답 값에 영향을 주지 않는 별개의 외부 연동 부수효과다.
        // PENDING 이면 발행 판정 컴포넌트가 걸러낸다.
        approvalPublisher.publishIfApproved(semesterMember);
        currentMember.completeSignup();

        // 가입이 확정되면 draft 는 역할을 다한다. 트랜잭션이 뒤에서 롤백되면 Redis 삭제는 되돌아오지 않지만,
        // 그 경우 draft 가 남는 쪽이 사용자 입력을 지키는 방향이라 보상 로직을 두지 않는다.
        signupDraftService.clear(currentMemberId);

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

        // 승인 알림은 현재 학기(IN_PROGRESS)가 아니라 모집 중 학기 행에 붙을 수 있어(#181) 학기 스코프 없이 조회하고,
        // 표시 여부는 도메인 술어가 판정한다. 복수 행이면 최신 학기 것을 보여준다.
        Long currentSemesterId =
                semesterQueryService.getCurrentSemester().map(Semester::getId).orElse(null);

        SemesterMember notificationTarget =
                semesterMemberRepository.findByMemberAndHasApprovedNotificationTrue(currentMember).stream()
                        .filter(semesterMember -> semesterMember.isApprovedNotificationVisible(currentSemesterId))
                        .max(Comparator.comparing(
                                semesterMember -> semesterMember.getSemester().getStartDate()))
                        .orElse(null);

        return MyInfoResponse.of(currentMember, notificationTarget, signupDraftService.exists(currentMember.getId()));
    }

    public void refreshJwtAndRotate(Cookie refreshTokenCookie, HttpServletResponse response) {
        // RT 만료되었는지 판단하기, 만료 또는 변조시 Exception
        if (refreshTokenCookie == null) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
        String refreshToken = refreshTokenCookie.getValue();
        Long memberId =
                Long.valueOf(jwtService.getClaimsFromRefreshToken(refreshToken).getSubject());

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
            Long memberId = Long.valueOf(
                    jwtService.getClaimsFromRefreshToken(refreshToken).getSubject());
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
