package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.dao.EventScoreRepository;
import com.hiarc.hiarc.domain.rating.dao.RatingRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.*;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.RatingUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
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

    private final RatingUtil ratingUtil;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterUtil semesterUtil;
    private final RatingRepository ratingRepository;
    private final EventScoreRepository eventScoreRepository;
    private final SeasonScoreRepository seasonScoreRepository;

    @Transactional(readOnly = true)
    public RatingInfoResponse getCurrentRatingInfo() {
        Event currentEvent = ratingUtil.getCurrentEvent().orElse(null);
        if (currentEvent != null) {
            return RatingInfoResponse.from(currentEvent.getSeason(), currentEvent);
        }

        Season currentSeason = ratingUtil.getCurrentSeason().orElse(null);
        if (currentSeason != null) {
            return RatingInfoResponse.from(currentSeason);
        }

        return RatingInfoResponse.from();
    }

    @Transactional(readOnly = true)
    public RatingDivisionRankingResponse getDivisionRanking(Integer division) {
        Semester semester = semesterUtil
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        List<Rating> ratings = semesterMemberRepository.findRatingsBySemesterAndDivision(
                semester, Division.getDivision(division), ApplicationStatus.APPROVED);
        int streakRatio = ratings.isEmpty()
                ? 0
                : (int) (ratings.stream()
                                .filter(rating -> rating.getStreak().isSolvedToday())
                                .count()
                        * 100
                        / ratings.size());

        Event currentEvent = ratingUtil.getCurrentEvent().orElse(null);
        if (currentEvent != null) {
            return new RatingDivisionRankingResponse(
                    streakRatio,
                    eventScoreRepository.findDivisionRankingBySeasonAndEvent(
                            Division.getDivision(division), currentEvent.getSeason(), currentEvent));
        }

        Season currentSeason = ratingUtil.getCurrentSeason().orElse(null);
        if (currentSeason != null) {
            return new RatingDivisionRankingResponse(
                    streakRatio,
                    seasonScoreRepository.findDivisionRankingBySeason(Division.getDivision(division), currentSeason));
        }

        return new RatingDivisionRankingResponse(
                streakRatio, ratingRepository.findDivisionRankingBySemester(Division.getDivision(division), semester));
    }

    @Transactional(readOnly = true)
    public Page<RatingStreakRankingResponse> getStreakRanking(Pageable pageable) {
        Semester currentSemester = semesterUtil
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
        Season currentSeason = ratingUtil.getCurrentSeason().orElse(null);

        return ratingRepository.findStreakRankingBySemester(
                currentSemester, pageable, Rating.currentServiceDate(), currentSeason);
    }

    @Transactional(readOnly = true)
    public RatingOverviewResponse getRatingOverview() {
        List<RatingScoreRankingResponse> div1Ranking;
        List<RatingScoreRankingResponse> div2Ranking;
        List<RatingScoreRankingResponse> div3Ranking;
        List<RatingScoreRankingResponse> eventRanking = null;
        List<RatingStreakRankingResponse> streakRanking;

        Semester currentSemester = semesterUtil
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        Season currentSeason = ratingUtil.getCurrentSeason().orElse(null);
        Event currentEvent = ratingUtil.getCurrentEvent().orElse(null);

        if (currentSeason != null && currentEvent != null) {
            div1Ranking = eventScoreRepository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_1, currentEvent.getSeason(), currentEvent, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = eventScoreRepository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_2, currentEvent.getSeason(), currentEvent, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = eventScoreRepository
                    .findDivisionRankingBySeasonAndEvent(
                            Division.DIV_3, currentEvent.getSeason(), currentEvent, PageRequest.of(0, 5))
                    .getContent();
            eventRanking = eventScoreRepository
                    .findRankingByEvent(currentSeason, currentEvent, PageRequest.of(0, 8))
                    .getContent();
        } else if (currentSeason != null) {
            div1Ranking = seasonScoreRepository
                    .findDivisionRankingBySeason(Division.DIV_1, currentSeason, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = seasonScoreRepository
                    .findDivisionRankingBySeason(Division.DIV_2, currentSeason, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = seasonScoreRepository
                    .findDivisionRankingBySeason(Division.DIV_3, currentSeason, PageRequest.of(0, 5))
                    .getContent();
        } else {
            div1Ranking = ratingRepository
                    .findDivisionRankingBySemester(Division.DIV_1, currentSemester, PageRequest.of(0, 5))
                    .getContent();
            div2Ranking = ratingRepository
                    .findDivisionRankingBySemester(Division.DIV_2, currentSemester, PageRequest.of(0, 5))
                    .getContent();
            div3Ranking = ratingRepository
                    .findDivisionRankingBySemester(Division.DIV_3, currentSemester, PageRequest.of(0, 5))
                    .getContent();
        }

        streakRanking = ratingRepository
                .findStreakRankingBySemester(
                        currentSemester, PageRequest.of(0, 6), Rating.currentServiceDate(), currentSeason)
                .getContent();

        return new RatingOverviewResponse(div1Ranking, div2Ranking, div3Ranking, eventRanking, streakRanking);
    }
}
