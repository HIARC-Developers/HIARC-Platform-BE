package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV3Repository;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.dto.response.MemberRatingInfoResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRatingService {

    // 회원은 member 모듈 것이지만 관리자 조회라 레이팅이 직접 읽는다(쓰지 않는다).
    private final MemberV3Repository memberV3Repository;
    private final RatingQueryService ratingQueryService;
    private final RatingV3Repository ratingV3Repository;
    private final SeasonScoreV3Repository seasonScoreV3Repository;
    private final EventScoreV3Repository eventScoreV3Repository;

    /**
     * 회원 한 명의 레이팅.
     *
     * <p>회원은 새 회원 번호나 solved.ac 핸들로 찾는다. 갱신 큐가 아직 처리하지 않은 회원은 레이팅이 없어 {@code RATING_NOT_FOUND} 다. 구
     * {@code rating_v2} 는 구 회원의 것이라 핸들이 같아도 새 회원에게 이어 붙이지 않는다.
     */
    @Transactional(readOnly = true)
    public MemberRatingInfoResponse getMemberRating(Long memberId, String handle) {
        MemberV3 member = findMember(memberId, handle);

        RatingV3 rating = ratingV3Repository
                .findByMember(member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_NOT_FOUND));

        // 시즌·이벤트가 없으면 조회 자체를 건너뛴다.
        Integer seasonScore = ratingQueryService
                .getCurrentSeason()
                .flatMap(season -> seasonScoreV3Repository.findBySeasonAndMember(season, member))
                .map(SeasonScoreV3::getScore)
                .orElse(null);

        Integer eventScore = ratingQueryService
                .getCurrentEvent()
                .flatMap(event -> eventScoreV3Repository.findByEventAndMember(event, member))
                .map(EventScoreV3::getScore)
                .orElse(null);

        return MemberRatingInfoResponse.from(rating, seasonScore, eventScore);
    }

    private MemberV3 findMember(Long memberId, String handle) {
        if (memberId != null) {
            return memberV3Repository
                    .findById(memberId)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        }
        if (handle != null) {
            return memberV3Repository
                    .findByHandleIgnoreCase(handle)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        }
        throw new GeneralException(ErrorStatus.BAD_REQUEST);
    }
}
