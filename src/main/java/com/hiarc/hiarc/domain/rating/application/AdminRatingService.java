package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.dao.EventScoreRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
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
    private final SeasonScoreRepository seasonScoreRepository;
    private final EventScoreRepository eventScoreRepository;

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

        Rating rating = member.getRating();

        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);
        Event currentEvent = ratingQueryService.getCurrentEvent().orElse(null);

        Integer seasonScore = seasonScoreRepository
                .findByRatingAndSeason(rating, currentSeason)
                .map(SeasonScore::getScore)
                .orElse(null);

        Integer eventScore = eventScoreRepository
                .findByRatingAndEvent(rating, currentEvent)
                .map(EventScore::getScore)
                .orElse(null);

        return MemberRatingInfoResponse.from(rating, seasonScore, eventScore);
    }
}
