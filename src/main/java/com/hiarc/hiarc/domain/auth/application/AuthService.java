package com.hiarc.hiarc.domain.auth.application;

import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.service.MemberRolePolicy;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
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
    private final MemberV3Repository memberV3Repository;
    private final MemberUtil memberUtil;
    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final MemberRolePolicy memberRolePolicy;
    private final SignupDraftService signupDraftService;
    private final SemesterMemberApprovalPublisher approvalPublisher;

    @Transactional
    public RecruitmentApplyResponse signup(SignupRequest request) {
        Semester currentRecruitingSemester = semesterQueryService
                .getCurrentRecruitingSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS));

        Long currentMemberId = memberUtil.getCurrentMemberIdOrThrow();

        MemberV3 currentMember = memberV3Repository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // 홍익대 이메일 인증이 소속 검증을 대신하므로 미인증 회원의 가입 차단
        if (currentMember.getEmailVerifiedAt() == null) {
            throw new GeneralException(ErrorStatus.EMAIL_NOT_VERIFIED);
        }

        if (semesterMemberV3Repository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_ALREADY_APPLIED);
        }

        MemberV3 studentIdMember =
                memberV3Repository.findByStudentId(request.studentId()).orElse(null);
        if (studentIdMember != null && studentIdMember != currentMember) {
            throw new GeneralException(ErrorStatus.STUDENTID_CONFLICT);
        }

        // 핸들은 사용자 입력이 아니라 solved.ac 로그인에서 확정되므로 여기서 검증·중복 확인을 하지 않음.
        // 중복은 solvedac_user_id 유니크와 핸들 이동 규칙(SolvedAcIdentityResolver)이 차단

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
                request.languages(),
                request.languageLevel(),
                request.motivations(),
                request.expectedActivity());

        SemesterMemberV3 semesterMember;
        if (currentMember.getAbsenceStatus() == AbsenceStatus.MILITARY_LEAVE) {
            // 군휴학은 자동 승인. 응답에서 바로 결과를 봐야 하는 동기 흐름이라 이벤트로 만들지 않되(EVENT.md 예외 5),
            // 등급 파생은 다른 경로와 같이 MemberRolePolicy 로 통일
            semesterMember = SemesterMemberV3.createApprovedSemesterMember(currentRecruitingSemester, currentMember);
            currentMember.updateMemberRole(
                    memberRolePolicy.derive(semesterMember.getAdminRole(), semesterMember.getApplicationStatus()));
        } else {
            semesterMember = SemesterMemberV3.createPendingSemesterMember(currentRecruitingSemester, currentMember);
        }

        semesterMemberV3Repository.save(semesterMember);
        // 군휴학 자동 승인도 학회원 승인이라 승인 이벤트 발행(PENDING 은 발행 판정 컴포넌트가 제외).
        // EVENT.md 예외 5 는 SemesterMemberV3 생성만 동기로 두라는 뜻이라, 응답 값에 영향이 없는 이 부수효과는 해당하지 않음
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
        MemberV3 currentMember = memberUtil.getCurrentMemberOrThrow();

        // 승인 알림은 현재 학기(IN_PROGRESS)가 아닌 모집 중 학기 행에 붙을 수 있어 학기 구분 없이 조회.
        // 표시 여부는 도메인 술어가 판정하고, 여러 행이면 최신 학기 것을 표시
        Long currentSemesterId =
                semesterQueryService.getCurrentSemester().map(Semester::getId).orElse(null);

        SemesterMemberV3 notificationTarget =
                semesterMemberV3Repository.findByMemberAndHasApprovedNotificationTrue(currentMember).stream()
                        .filter(semesterMember -> semesterMember.isApprovedNotificationVisible(currentSemesterId))
                        .max(Comparator.comparing(
                                semesterMember -> semesterMember.getSemester().getStartDate()))
                        .orElse(null);

        return MyInfoResponse.of(currentMember, notificationTarget, signupDraftService.exists(currentMember.getId()));
    }

    public void refreshJwtAndRotate(Cookie refreshTokenCookie, HttpServletResponse response) {
        if (refreshTokenCookie == null) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
        String refreshToken = refreshTokenCookie.getValue();
        Long memberId =
                Long.valueOf(jwtService.getClaimsFromRefreshToken(refreshToken).getSubject());

        MemberV3 member = memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        // request cookie의 RT와 Redis의 RT 대조
        if (!jwtService.isRefreshTokenValid(member, refreshToken)) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }

        String newAccessToken = jwtService.createAccessToken(member);

        // RT 발급 및 redis 저장
        String newRefreshToken = jwtService.createRefreshToken(member);

        ResponseCookie newAccessTokenCookie = cookieProvider.generateAccessTokenCookie(newAccessToken);
        response.addHeader(HttpHeaders.SET_COOKIE, newAccessTokenCookie.toString());

        ResponseCookie newRefreshTokenCookie = cookieProvider.generateRefreshTokenCookie(newRefreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE, newRefreshTokenCookie.toString());
    }

    public void logout(Cookie refreshTokenCookie, HttpServletResponse response) {
        try {
            String refreshToken = refreshTokenCookie.getValue();
            Long memberId = Long.valueOf(
                    jwtService.getClaimsFromRefreshToken(refreshToken).getSubject());
            MemberV3 member = memberV3Repository.findById(memberId).orElse(null);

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
