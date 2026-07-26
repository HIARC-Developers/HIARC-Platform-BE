package com.hiarc.hiarc.global.util;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingRecordDto;
import com.hiarc.hiarc.domain.rating.application.RatingScoreService;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.*;
import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import com.hiarc.hiarc.global.solvedac.dto.SolvedProblemDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 레이팅 오케스트레이션 브릿지 (해체 진행중).
 *
 * <p>점수 갱신 계열은 M2-2에서 {@link RatingScoreService}로 이동했고 이 클래스는 호출부 파손을 격리하기 위한 위임만 남는다. 조회 계열은 M2-3에서
 * RatingQueryService로 이동하며 이 클래스는 삭제 예정.
 */
@Component
@RequiredArgsConstructor
public class RatingUtil {

    private final SeasonRepository seasonRepository;
    private final SeasonScoreRepository seasonScoreRepository;
    private final EventRepository eventRepository;
    private final RatingScoreService ratingScoreService;

    @Transactional(readOnly = true)
    public Optional<Season> getCurrentSeason() {
        return seasonRepository.findAll().stream().filter(Season::isInProgress).findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Event> getCurrentEvent() {
        return eventRepository.findAll().stream().filter(Event::isInProgress).findFirst();
    }

    public void updateRatingStats(String bojHandle, SolvedProblemDto solvedProblemDto) {
        ratingScoreService.updateRatingStats(bojHandle, solvedProblemDto);
    }

    public void updateSolvedWithScore(Rating rating, Solved newSolved) {
        ratingScoreService.updateSolvedWithScore(rating, newSolved);
    }

    public void updateRatingTier(String bojHandle, Tier tier) {
        ratingScoreService.updateRatingTier(bojHandle, tier);
    }

    @Transactional
    public MemberRatingDto getMemberRatingDto(Rating rating) {
        Integer currentSeasonScore = getCurrentSeason()
                .flatMap(season -> seasonScoreRepository.findByRatingAndSeason(rating, season))
                .map(SeasonScore::getScore)
                .orElse(null); // null 대신 기본값(예: 0) 가능

        List<SeasonScore> seasonScores = seasonScoreRepository.findAllByRating(rating).stream()
                .filter(seasonScore -> seasonScore.getSeason().getSeasonStatus() == ActiveStatus.CLOSED)
                .toList();

        List<MemberRatingRecordDto> ratingRecords = getMemberTop10RatingRecords(seasonScores);

        return new MemberRatingDto(currentSeasonScore, rating.getTotalScore(), rating.getDailyScore(), ratingRecords);
    }

    @Transactional
    protected List<MemberRatingRecordDto> getMemberTop10RatingRecords(List<SeasonScore> seasonScores) {
        List<MemberRatingRecordDto> memberTop10RatingRecords = new ArrayList<>();
        for (SeasonScore seasonScore : seasonScores) {
            if (seasonScore.getRanking() == null) {
                updateSeasonRanking(seasonScore.getSeason(), seasonScore.getDivision());
            }
            if (seasonScore.getRanking() <= 10) {
                memberTop10RatingRecords.add(MemberRatingRecordDto.from(seasonScore));
            }
        }
        return memberTop10RatingRecords;
    }

    @Transactional
    protected void updateSeasonRanking(Season season, Division division) {
        List<SeasonScore> seasonScores =
                seasonScoreRepository.findAllBySeasonAndDivisionOrderByScoreDesc(season, division);

        int ranking = 1;
        int prevScore = Integer.MIN_VALUE; // 존재할 수 없는 점수 값
        int count = 0;

        for (SeasonScore seasonScore : seasonScores) {
            count++;
            if (seasonScore.getScore() != prevScore) {
                ranking = count;
                prevScore = seasonScore.getScore();
            }
            seasonScore.updateRanking(ranking);
        }
    }

    @Transactional
    public StreakInfoDto getStreakInfoDto(Rating rating) {
        return StreakInfoDto.of(rating.getStreak(), getCurrentSeason().orElse(null));
    }
}
