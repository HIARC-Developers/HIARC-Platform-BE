package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.*;
import com.hiarc.hiarc.domain.rating.dto.response.MemberRatingInfoResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRatingService {

    private final MemberRepository memberRepository;
    private final RatingQueryService ratingQueryService;
    private final SeasonScoreV2Repository seasonScoreV2Repository;
    private final EventScoreV2Repository eventScoreV2Repository;
    private final RatingV2Repository ratingV2Repository;

    @Transactional(readOnly = true)
    public MemberRatingInfoResponse getMemberRating(Long memberId, String linearSolveHandle) {
        Member member;
        if (memberId != null) {
            member = memberRepository
                    .findById(memberId)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        } else if (linearSolveHandle != null) {
            member = memberRepository
                    .findByLinearSolveHandleIgnoreCase(linearSolveHandle)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        } else {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }

        RatingV2 rating = ratingV2Repository
                .findByMember(member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_NOT_FOUND));

        // 시즌·이벤트가 없으면 조회 자체를 건너뛴다. 구 코드는 null 을 그대로 넘겨 리포지토리가
        // "season IS NULL" 로 조회하게 두었는데, 의미가 없는 질의다.
        Integer seasonScore = ratingQueryService
                .getCurrentSeason()
                .flatMap(season -> seasonScoreV2Repository.findBySeasonAndMember(season, member))
                .map(SeasonScoreV2::getScore)
                .orElse(null);

        Integer eventScore = ratingQueryService
                .getCurrentEvent()
                .flatMap(event -> eventScoreV2Repository.findByEventAndMember(event, member))
                .map(EventScoreV2::getScore)
                .orElse(null);

        return MemberRatingInfoResponse.from(rating, seasonScore, eventScore);
    }
}
