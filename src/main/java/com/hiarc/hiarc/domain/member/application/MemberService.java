package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.rating.application.RatingQueryService;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import com.hiarc.hiarc.domain.recruitment.dto.response.MemberIdResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.oauth2.OidcMemberInfo;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final AwardRepository awardRepository;
    private final MemberUtil memberUtil;
    private final RatingQueryService ratingQueryService;

    /**
     * 레거시 OAuth2(userinfo) 로그인 경로. M2-3 에서 {@code fetchOrCreateFromOidc} 로 대체·삭제된다.
     *
     * <p>엔티티가 더 이상 {@code OAuth2User} 를 받지 않으므로 여기서 {@link OidcMemberInfo} 로 변환만 해 둔다. handle 클레임 추출은 OIDC
     * 경로(M2-2)에서 이루어지므로 이 경로에서는 null 이다.
     */
    @Transactional
    public Member fetchOrCreateFromOAuth(OAuth2User oAuth2User) {
        return memberRepository
                .findByOauthId(oAuth2User.getName())
                .orElseGet(() ->
                        memberRepository.save(Member.createGuestOf(new OidcMemberInfo(oAuth2User.getName(), null))));
    }

    /**
     * OIDC 신원으로 회원을 조회하거나 생성한다.
     *
     * <p>지금은 레거시와 동일하게 sub 단독 조회에 위임한다. 재바인딩·핸들 동기화를 포함한 §3.3 4단계 규칙은 M2-3 에서 이 자리에 들어온다.
     */
    @Transactional
    public Member fetchOrCreateFromOidc(OidcMemberInfo oidcMemberInfo) {
        return memberRepository
                .findByOauthId(oidcMemberInfo.sub())
                .orElseGet(() -> memberRepository.save(Member.createGuestOf(oidcMemberInfo)));
    }

    @Transactional
    public MemberProfileResponse getMyProfile() {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

        Member member = findMemberById(memberId);

        MemberRatingDto rating = ratingQueryService.getMemberRatingDto(member.getRating());
        StreakInfoDto streak = ratingQueryService.getStreakInfoDto(member.getRating());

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

        MemberRatingDto rating = ratingQueryService.getMemberRatingDto(member.getRating());
        StreakInfoDto streak = ratingQueryService.getStreakInfoDto(member.getRating());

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

    private Member findMemberById(Long memberId) {
        return memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private Member findMemberByHandle(String handle) {
        return memberRepository
                .findByBojHandle(handle)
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
                            member.getBojHandle(),
                            member.getStudentId(),
                            member.getPhoneAddress(),
                            member.getEmail(),
                            member.getDepartment());
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MemberIdResponse getMemberId(String bojHandle) {
        Member member = memberRepository
                .findByBojHandle(bojHandle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() != MemberRole.REGULAR && member.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        return new MemberIdResponse(member.getId());
    }
}
