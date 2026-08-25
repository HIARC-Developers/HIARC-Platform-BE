package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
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

@Service
@RequiredArgsConstructor
public class RatingService {

    private final RatingQueryService ratingQueryService;
    private final SemesterQueryService semesterQueryService;
    private final RatingV2Repository ratingV2Repository;
    private final EventScoreV2Repository eventScoreV2Repository;
    private final SeasonScoreV2Repository seasonScoreV2Repository;

    @Transactional(readOnly = true)
    public RatingInfoResponse getCurrentRatingInfo() {
        Event currentEvent = ratingQueryService.getCurrentEvent().orElse(null);
        if (currentEvent != null) {
            return RatingInfoResponse.from(currentEvent.getSeason(), currentEvent);
        }

        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);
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

        List<RatingV2> ratings =
                ratingV2Repository.findAllBySemesterAndDivision(semester, Division.getDivision(division));
        int streakRatio = ratings.isEmpty()
                ? 0
                : (int) (ratings.stream()
                                .filter(rating -> rating.getStreak().isSolvedToday())
                                .count()
                        * 100
                        / ratings.size());

        Event currentEvent = ratingQueryService.getCurrentEvent().orElse(null);
        if (currentEvent != null) {
            return new RatingDivisionRankingResponse(
                    streakRatio,
                    eventScoreV2Repository.findDivisionRankingBySeasonAndEvent(
                            Division.getDivision(division), currentEvent.getSeason(), currentEvent));
        }

        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);
        if (currentSeason != null) {
            return new RatingDivisionRankingResponse(
                    streakRatio,
                    seasonScoreV2Repository.findDivisionRankingBySeason(Division.getDivision(division), currentSeason));
        }

        return new RatingDivisionRankingResponse(
                streakRatio,
                ratingV2Repository.findDivisionRankingBySemester(Division.getDivision(division), semester));
    }

    @Transactional(readOnly = true)
    public Page<RatingStreakRankingResponse> getStreakRanking(Pageable pageable) {
        Semester currentSemester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);

        return ratingV2Repository.findStreakRankingBySemester(currentSemester, pageable, currentSeason);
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
            div1Ranking = eventScoreV2Repository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_1, currentEvent.getSeason(), currentEvent, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = eventScoreV2Repository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_2, currentEvent.getSeason(), currentEvent, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = eventScoreV2Repository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_3, currentEvent.getSeason(), currentEvent, PageRequest.of(0, 5))
                    .getContent();
            eventRanking = eventScoreV2Repository
                    .findRankingByEvent(currentSeason, currentEvent, PageRequest.of(0, 8))
                    .getContent();
        } else if (currentSeason != null) {
            div1Ranking = seasonScoreV2Repository
                    .findDivisionRankingBySeason(Division.DIV_1, currentSeason, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = seasonScoreV2Repository
                    .findDivisionRankingBySeason(Division.DIV_2, currentSeason, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = seasonScoreV2Repository
                    .findDivisionRankingBySeason(Division.DIV_3, currentSeason, PageRequest.of(0, 5))
                    .getContent();
        } else {
            div1Ranking = ratingV2Repository
                    .findDivisionRankingBySemester(Division.DIV_1, currentSemester, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = ratingV2Repository
                    .findDivisionRankingBySemester(Division.DIV_2, currentSemester, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = ratingV2Repository
                    .findDivisionRankingBySemester(Division.DIV_3, currentSemester, PageRequest.of(0, 5))
                    .getContent();
        }

        streakRanking = ratingV2Repository
                .findStreakRankingBySemester(currentSemester, PageRequest.of(0, 6), currentSeason)
                .getContent();

        return new RatingOverviewResponse(div1Ranking, div2Ranking, div3Ranking, eventRanking, streakRanking);
    }
}
