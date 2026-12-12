package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV3Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.*;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 하이팅 조회 서비스.
 *
 * <p><b>분기 규칙</b> — 세 조회({@code /rating/now}, 디비전 랭킹, 오버뷰)가 같은 규칙을 공유한다: <b>시즌이 진행 중일 때만</b>
 * 시즌(및 이벤트) 점수를 쓰고, 아니면 학기 total 점수를 쓴다. 이벤트가 시즌 기간 밖에 걸쳐 있으면 무시한다 — 시즌 밖에서는 항상 total 이
 * 기준이라는 요구사항 때문이다. 이벤트 분기의 시즌 인자도 {@code event.getSeason()} 이 아니라 <b>진행 중인 시즌</b>으로 통일한다.
 */
@Service
@RequiredArgsConstructor
public class RatingService {

    private final RatingQueryService ratingQueryService;
    private final SemesterQueryService semesterQueryService;
    private final RatingV3Repository ratingV3Repository;
    private final EventScoreV3Repository eventScoreV3Repository;
    private final SeasonScoreV3Repository seasonScoreV3Repository;

    @Transactional(readOnly = true)
    public RatingInfoResponse getCurrentRatingInfo() {
        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);
        Event currentEvent = ratingQueryService.getCurrentEvent().orElse(null);

        if (currentSeason != null && currentEvent != null) {
            return RatingInfoResponse.from(currentSeason, currentEvent);
        }
        if (currentSeason != null) {
            return RatingInfoResponse.from(currentSeason);
        }
        return RatingInfoResponse.from();
    }

    @Transactional(readOnly = true)
    public RatingDivisionRankingResponse getDivisionRanking(Integer division) {
        Semester semester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        List<RatingV3> ratings =
                ratingV3Repository.findAllBySemesterAndDivision(semester, Division.getDivision(division));
        int streakRatio = ratings.isEmpty()
                ? 0
                : (int) (ratings.stream()
                                .filter(rating -> rating.getStreak().isSolvedOn(Rating.currentServiceDate()))
                                .count()
                        * 100
                        / ratings.size());

        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);
        Event currentEvent = ratingQueryService.getCurrentEvent().orElse(null);

        if (currentSeason != null && currentEvent != null) {
            return new RatingDivisionRankingResponse(
                    streakRatio,
                    eventScoreV3Repository.findDivisionRankingBySeasonAndEvent(
                            Division.getDivision(division), currentSeason, currentEvent));
        }
        if (currentSeason != null) {
            return new RatingDivisionRankingResponse(
                    streakRatio,
                    seasonScoreV3Repository.findDivisionRankingBySeason(Division.getDivision(division), currentSeason));
        }

        return new RatingDivisionRankingResponse(
                streakRatio,
                ratingV3Repository.findDivisionRankingBySemester(Division.getDivision(division), semester));
    }

    @Transactional(readOnly = true)
    public Page<RatingStreakRankingResponse> getStreakRanking(Pageable pageable) {
        Semester currentSemester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);

        return ratingV3Repository.findStreakRankingBySemester(currentSemester, pageable, currentSeason);
    }

    @Transactional(readOnly = true)
    public RatingOverviewResponse getRatingOverview() {
        List<RatingScoreRankingResponse> div1Ranking;
        List<RatingScoreRankingResponse> div2Ranking;
        List<RatingScoreRankingResponse> div3Ranking;
        List<RatingScoreRankingResponse> eventRanking = null;
        List<RatingStreakRankingResponse> streakRanking;

        Semester currentSemester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);
        Event currentEvent = ratingQueryService.getCurrentEvent().orElse(null);

        if (currentSeason != null && currentEvent != null) {
            div1Ranking = eventScoreV3Repository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_1, currentSeason, currentEvent, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = eventScoreV3Repository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_2, currentSeason, currentEvent, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = eventScoreV3Repository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_3, currentSeason, currentEvent, PageRequest.of(0, 5))
                    .getContent();
            eventRanking = eventScoreV3Repository
                    .findRankingByEvent(currentSeason, currentEvent, PageRequest.of(0, 8))
                    .getContent();
        } else if (currentSeason != null) {
            div1Ranking = seasonScoreV3Repository
                    .findDivisionRankingBySeason(Division.DIV_1, currentSeason, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = seasonScoreV3Repository
                    .findDivisionRankingBySeason(Division.DIV_2, currentSeason, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = seasonScoreV3Repository
                    .findDivisionRankingBySeason(Division.DIV_3, currentSeason, PageRequest.of(0, 5))
                    .getContent();
        } else {
            div1Ranking = ratingV3Repository
                    .findDivisionRankingBySemester(Division.DIV_1, currentSemester, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = ratingV3Repository
                    .findDivisionRankingBySemester(Division.DIV_2, currentSemester, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = ratingV3Repository
                    .findDivisionRankingBySemester(Division.DIV_3, currentSemester, PageRequest.of(0, 5))
                    .getContent();
        }

        streakRanking = ratingV3Repository
                .findStreakRankingBySemester(currentSemester, PageRequest.of(0, 6), currentSeason)
                .getContent();

        return new RatingOverviewResponse(div1Ranking, div2Ranking, div3Ranking, eventRanking, streakRanking);
    }
}
