package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.rating.application.RatingQueryService;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import com.hiarc.hiarc.domain.recruitment.dto.response.MemberIdResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberV3Repository memberV3Repository;
    private final AwardRepository awardRepository;
    private final MemberUtil memberUtil;
    private final RatingQueryService ratingQueryService;

    /** 프로필의 레이팅 블록이 종료된 시즌의 랭킹을 채워 저장하므로 읽기 전용이 아니다. */
    @Transactional
    public MemberProfileResponse getMyProfile() {
        MemberV3 member = findMemberById(memberUtil.getCurrentMemberIdOrThrow());
        return toProfile(member);
    }

    @Transactional(readOnly = true)
    public MySignupInfoResponse getMySignupInfo() {
        Long memberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 member = findMemberById(memberId);
        return MySignupInfoResponse.from(member);
    }

    /** 다른 회원의 프로필. 전환 전 회원 번호는 {@code member_v3} 에 없으므로 404 다. 읽기 전용이 아닌 이유는 {@link #getMyProfile()} 과 같다. */
    @Transactional
    public MemberProfileResponse getMemberProfile(Long memberId) {
        MemberV3 member = findMemberById(memberId);

        if (member.getMemberRole() != MemberRole.REGULAR && member.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        return toProfile(member);
    }

    /**
     * 프로필 응답. 수상은 이 회원({@code member_v3_id})의 것만 싣는다. 전환 전 수상은 구 회원에 묶여 있고 새 회원과 이어 붙이지 않는다.
     *
     * <p>레이팅은 {@code rating_v3} 를 읽는다. 갱신 큐가 아직 한 번도 돌지 않은 회원은 레이팅이 없으므로 디비전·티어를 비우고 점수 0, 빈
     * 스트릭으로 응답한다. 구 {@code rating_v2} 는 구 회원의 것이라 새 회원에게 붙이지 않는다.
     */
    private MemberProfileResponse toProfile(MemberV3 member) {
        List<MemberAwardDto> awards = awardRepository.findByMemberId(member.getId()).stream()
                .map(MemberService::toAwardDto)
                .toList();
        return ratingQueryService
                .findRating(member)
                .map(rating -> MemberProfileResponse.of(
                        member,
                        rating.getDivision(),
                        rating.getTier(),
                        ratingQueryService.getMemberRatingDto(rating),
                        ratingQueryService.getStreakInfoDto(rating),
                        awards))
                .orElseGet(() -> MemberProfileResponse.of(member, null, null, emptyRating(), emptyStreak(), awards));
    }

    private static MemberAwardDto toAwardDto(Award award) {
        return new MemberAwardDto(
                award.getId(), award.getAwardDate(), award.getOrganization(), award.getName(), award.getAwardDetail());
    }

    private static MemberRatingDto emptyRating() {
        return new MemberRatingDto(null, 0, 0, List.of());
    }

    private StreakInfoDto emptyStreak() {
        return StreakInfoDto.of(
                Streak.createEmptyStreak(),
                ratingQueryService.getCurrentSeason().orElse(null));
    }

    private MemberV3 findMemberById(Long memberId) {
        return memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void updateIntroduction(UpdateIntroductionRequest requestDto) {
        Long memberId = memberUtil.getCurrentMemberIdOrThrow();

        validateIntroduction(requestDto.introduction());

        MemberV3 member = findMemberById(memberId);
        member.updateIntroduction(requestDto.introduction());
    }

    private void validateIntroduction(String introduction) {
        if (introduction != null && introduction.length() > 42) {
            throw new GeneralException(ErrorStatus.INVALID_MEMBER_INFO);
        }
    }

    @Transactional(readOnly = true)
    public MemberIdResponse getMemberId(String handle) {
        MemberV3 member = memberV3Repository
                .findByHandleIgnoreCase(handle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() != MemberRole.REGULAR && member.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        return new MemberIdResponse(member.getId());
    }
}
