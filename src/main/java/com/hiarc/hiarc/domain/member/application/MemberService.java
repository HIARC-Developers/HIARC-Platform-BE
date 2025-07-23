package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import java.nio.file.AccessDeniedException;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;

    @Transactional
    public Member fetchOrCreateFromOAuth(OAuth2User oAuth2User) {
        return memberRepository
                .findByOauthId(oAuth2User.getName())
                .orElseGet(() -> memberRepository.save(Member.createGuestOf(oAuth2User)));
    }

    @Transactional(readOnly = true)
    public MemberProfileResponse getMemberProfile(Long memberId) {
        Member member = findMemberById(memberId);

        return MemberProfileResponse.builder()
                .bojHandle(member.getBojHandle())
                .name(member.getName())
                .division(member.getRating().getDivision())
                .tier(member.getRating().getTier())
                .introduction(member.getIntroduction())
                .build();
    }

    private Member findMemberById(Long memberId) {
        return memberRepository
                .findById(memberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private Member findMemberByHandle(String handle) {
        return memberRepository
                .findByBojHandle(handle)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void updateIntroduction(Long memberId, UpdateIntroductionRequest requestDto, Long requesterId)
            throws AccessDeniedException {
        validateSelfAccess(memberId, requesterId);
        validateIntroduction(requestDto.getIntroduction());

        Member member = findMemberById(memberId);
        member.updateIntroduction(requestDto.getIntroduction());
    }

    private void validateSelfAccess(Long memberId, Long requesterId) throws AccessDeniedException {
        if (!memberId.equals(requesterId)) {
            throw new AccessDeniedException("본인만 접근할 수 있습니다.");
        }
    }

    private void validateIntroduction(String introduction) throws IllegalArgumentException {
        if (introduction != null && introduction.length() > 42) {
            throw new IllegalArgumentException("자기소개는 42자를 초과할 수 없습니다.");
        }
    }

    @Transactional(readOnly = true)
    public HitingScoreResponse getHitingScore(Long memberId) {
        Member member = findMemberById(memberId);

        return HitingScoreResponse
                .builder()
                .seasonScore(member.getRating().)
                .build();
    }

    @Transactional(readOnly = true)
    public StreakInfoResponse getStreakInfo(Long memberId) {

        return hitingService.getMemberStreakInfo(memberId);
    }

    @Transactional(readOnly = true)
    public StreakHeatmapResposne getStreakHeatmap(Long memberId) {
        return hitingService.getMemberStreakHeatmap(memberId);
    }

    @Transactional(readOnly = true)
    public List<ExcellentSeasonResponse> getExcellentSeasons(Long memberId) {
        return hitingService.getMemberExcellentSeasons(memberId);
    }

    @Transactional(readOnly = true)
    public
}
