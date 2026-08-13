package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.OauthProvider;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.rating.application.RatingQueryService;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import com.hiarc.hiarc.domain.recruitment.dto.response.MemberIdResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.oauth2.OidcMemberInfo;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final AwardRepository awardRepository;
    private final MemberUtil memberUtil;
    private final RatingQueryService ratingQueryService;
    private final RatingV2Repository ratingV2Repository;

    /**
     * OIDC 신원으로 회원을 조회하거나 생성한다 (PLAN §3.3).
     *
     * <ol>
     *   <li>(LINEARSOLVE, sub) 로 이미 연결된 회원이 있으면 핸들만 동기화하고 반환한다.
     *   <li>핸들이 같은 레거시 Google 회원이 있으면 <b>단 한 번</b> LinearSolve 로 재바인딩한다(기존 회원의 유일한 이행 경로).
     *   <li>핸들 주인이 이미 다른 LinearSolve 계정이면 계정 탈취로 보고 거부한다. provider 를 알 수 없는 계정도 같은 이유로 거부한다(fail
     *       closed).
     *   <li>아무것도 없으면 새 게스트를 만든다. 이메일은 이 시점에 확보되지 않는다.
     * </ol>
     *
     * <p>새 게스트에게는 {@link RatingV2} 도 함께 만든다. 구 {@code Rating} 은 {@code Member.createGuestOf} 안에서 cascade
     * 로 딸려 오지만, v2 는 <b>일부러 명시적으로 저장한다</b> — 레이팅이 어디서 생기는지 코드에서 보이게 하기 위해서다. 구 구조에서는
     * {@code RatingRepository.save} 가 코드 어디에도 없어 생성 지점을 찾으려면 엔티티 cascade 설정을 읽어야 했다.
     *
     * <p>재바인딩 경로(2번)의 회원은 <b>이미 존재하던 회원</b>이라 V10 백필이 이미 {@code rating_v2} 를 만들어 뒀다.
     */
    @Transactional
    public Member fetchOrCreateFromOidc(OidcMemberInfo oidcMemberInfo) {
        String sub = oidcMemberInfo.sub();
        String handle = oidcMemberInfo.handle();

        Optional<Member> linked = memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, sub);
        if (linked.isPresent()) {
            Member member = linked.get();
            // provider 응답은 정규화된 핸들이므로, 다르면 그대로 따라간다(대소문자 변경 포함).
            if (StringUtils.hasText(handle) && !handle.equals(member.getLinearSolveHandle())) {
                member.syncLinearSolveHandle(handle);
            }
            return member;
        }

        Optional<Member> handleOwner = StringUtils.hasText(handle)
                ? memberRepository.findByLinearSolveHandleIgnoreCase(handle)
                : Optional.empty();

        if (handleOwner.isPresent()) {
            Member member = handleOwner.get();
            if (member.getOauthProvider() != OauthProvider.GOOGLE) {
                throw new GeneralException(ErrorStatus.HANDLE_ALREADY_LINKED);
            }
            log.warn(
                    "LinearSolve 재바인딩: memberId={}, previousOauthId={}, newSub={}, handle={}",
                    member.getId(),
                    member.getOauthId(),
                    sub,
                    handle);
            member.rebindToLinearSolve(sub);
            return member;
        }

        Member guest = memberRepository.save(Member.createGuestOf(oidcMemberInfo));
        ratingV2Repository.save(RatingV2.createFor(guest));
        return guest;
    }

    @Transactional
    public MemberProfileResponse getMyProfile() {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

        Member member = findMemberById(memberId);

        RatingV2 ratingV2 = findRatingOf(member);
        MemberRatingDto rating = ratingQueryService.getMemberRatingDto(ratingV2);
        StreakInfoDto streak = ratingQueryService.getStreakInfoDto(ratingV2);

        // Award 정보 수집 - Member를 참조하는 Award 엔티티에서 데이터를 가져와서 매핑
        List<Award> memberAwards = awardRepository.findByMemberId(memberId);
        List<MemberAwardDto> awards = memberAwards.stream()
                .map(award -> new MemberAwardDto(
                        award.getId(),
                        award.getAwardDate(),
                        award.getOrganization(),
                        award.getName(),
                        award.getAwardDetail()))
                .collect(Collectors.toList());

        return MemberProfileResponse.of(member, rating, streak, awards);
    }

    @Transactional(readOnly = true)
    public MySignupInfoResponse getMySignupInfo() {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));
        Member member = findMemberById(memberId);
        return MySignupInfoResponse.from(member);
    }

    @Transactional
    public MemberProfileResponse getMemberProfile(Long memberId) {
        Member member = findMemberById(memberId);

        if (member.getMemberRole() != MemberRole.REGULAR && member.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        RatingV2 ratingV2 = findRatingOf(member);
        MemberRatingDto rating = ratingQueryService.getMemberRatingDto(ratingV2);
        StreakInfoDto streak = ratingQueryService.getStreakInfoDto(ratingV2);

        // Award 정보 수집 - Member를 참조하는 Award 엔티티에서 데이터를 가져와서 매핑
        List<Award> memberAwards = awardRepository.findByMemberId(memberId);
        List<MemberAwardDto> awards = memberAwards.stream()
                .map(award -> new MemberAwardDto(
                        award.getId(),
                        award.getAwardDate(),
                        award.getOrganization(),
                        award.getName(),
                        award.getAwardDetail()))
                .collect(Collectors.toList());

        return MemberProfileResponse.of(member, rating, streak, awards);
    }

    /**
     * 회원의 레이팅 v2.
     *
     * <p>전 회원에게 존재해야 한다 — V10 백필이 기존 회원을, {@link #fetchOrCreateFromOidc} 가 신규 회원을 만든다. 없다면 둘 중
     * 하나가 깨진 것이므로 조용히 기본값을 만들지 않고 드러낸다.
     */
    private RatingV2 findRatingOf(Member member) {
        return ratingV2Repository
                .findByMember(member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_NOT_FOUND));
    }

    private Member findMemberById(Long memberId) {
        return memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private Member findMemberByHandle(String handle) {
        return memberRepository
                .findByLinearSolveHandleIgnoreCase(handle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void updateIntroduction(UpdateIntroductionRequest requestDto) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

        validateSelfAccess(memberId, memberId);
        validateIntroduction(requestDto.introduction());

        Member member = findMemberById(memberId);
        member.updateIntroduction(requestDto.introduction());
    }

    private void validateSelfAccess(Long memberId, Long requesterId) {
        if (!memberId.equals(requesterId)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
    }

    private void validateIntroduction(String introduction) {
        if (introduction != null && introduction.length() > 42) {
            throw new GeneralException(ErrorStatus.INVALID_MEMBER_INFO);
        }
    }

    @Transactional(readOnly = true)
    public List<MemberDto> findMembersBySemester(Long semesterId) {
        List<SemesterMember> semesterMembers = semesterMemberRepository.findBySemesterId(semesterId);
        return semesterMembers.stream()
                .filter(semesterMember -> semesterMember.getApplicationStatus() == ApplicationStatus.APPROVED)
                .map(semesterMember -> {
                    Member member = semesterMember.getMember();
                    return new MemberDto(
                            member.getName(),
                            member.getLinearSolveHandle(),
                            member.getStudentId(),
                            member.getPhoneAddress(),
                            member.getEmail(),
                            member.getDepartment());
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MemberIdResponse getMemberId(String linearSolveHandle) {
        Member member = memberRepository
                .findByLinearSolveHandleIgnoreCase(linearSolveHandle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() != MemberRole.REGULAR && member.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        return new MemberIdResponse(member.getId());
    }
}
