package com.hiarc.hiarc.global.util;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingRecordDto;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.*;
import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.solvedac.SolvedAcService;
import com.hiarc.hiarc.global.solvedac.dto.SolvedProblemDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class RatingUtil {

    private final SolvedAcService solvedAcService;
    private final MemberRepository memberRepository;
    private final SeasonRepository seasonRepository;
    private final SeasonScoreRepository seasonScoreRepository;
    private final EventRepository eventRepository;
    private final EventScoreRepository eventScoreRepository;

    @Transactional(readOnly = true)
    public Optional<Season> getCurrentSeason() {
        return seasonRepository.findAll().stream().filter(Season::isInProgress).findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Event> getCurrentEvent() {
        return eventRepository.findAll().stream().filter(Event::isInProgress).findFirst();
    }

    @Transactional
    public void updateRatingStats(String bojHandle, SolvedProblemDto solvedProblemDto) {
        Member member = memberRepository
                .findByBojHandle(bojHandle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Rating rating = member.getRating();

        // initialize 안되어있었다면 initialize.
        if (!rating.isSolvedUpdateActivated()) {
            rating.updateSolved(Solved.createSolved(solvedProblemDto));
            rating.activateSolvedUpdate();
        }

        updateSolvedWithScore(rating, Solved.createSolved(solvedProblemDto));
    }

    @Transactional
    public void updateSolvedWithScore(Rating rating, Solved newSolved) {
        // solved 새로 갱신
        Solved oldSolved = rating.getSolved();
        rating.updateSolved(newSolved);

        // totalSolved 같으면 종료
        if (oldSolved.getTotalSolved().equals(newSolved.getTotalSolved())) {
            return;
        }

        // totalSolved 다르면 하이팅 점수 갱신

        // 점수차이 분석 -> scoreDiff
        int scoreDiff = Solved.calculateScoreDiff(oldSolved, newSolved);

        Season currentSeason = getCurrentSeason().orElse(null);
        Event currentEvent = getCurrentEvent().orElse(null);

        // Event 중이라면 EventScore 갱신
        if (currentEvent != null) {
            scoreDiff *= currentEvent.getScoreMultiplier(); // 이벤트 배율 적용
            EventScore eventScore = eventScoreRepository
                    .findByRatingAndEvent(rating, currentEvent)
                    .orElse(null);
            if (eventScore == null) { // eventScore 레코드 존재하지 않을 경우 생성
                eventScore = EventScore.createEventScore(currentEvent, rating);
                eventScoreRepository.save(eventScore);
            }
            eventScore.increaseScore(scoreDiff);
        }

        // Season 중이라면 SeasonScore 갱신
        if (currentSeason != null) {
            SeasonScore seasonScore = seasonScoreRepository
                    .findByRatingAndSeason(rating, currentSeason)
                    .orElse(null);
            if (seasonScore == null) {
                seasonScore = SeasonScore.createSeasonScore(currentSeason, rating);
                seasonScoreRepository.save(seasonScore);
            }
            seasonScore.increaseScore(scoreDiff);
        }

        // dailyScore, totalScore, streak 갱신
        rating.increaseScore(scoreDiff);
    }

    @Transactional
    public void updateRatingTier(String bojHandle, Tier tier) {
        Member member = memberRepository
                .findByBojHandle(bojHandle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Rating rating = member.getRating();

        // initialized 안되어있었다면 initialize. 시즌중이라면, initialized 안된 회원에 한해서 division 바뀔 수 있음.
        if (!rating.isTierUpdateActivated()) {
            Season currentSeason = getCurrentSeason().orElse(null);
            if (currentSeason != null) {
                SeasonScore seasonScore = seasonScoreRepository
                        .findByRatingAndSeason(rating, currentSeason)
                        .orElse(null);
                if (seasonScore == null) {
                    seasonScore = SeasonScore.createSeasonScore(currentSeason, rating);
                    seasonScoreRepository.save(seasonScore);
                }
                seasonScore.updateDivision(tier);
            }
            rating.activateTierUpdate();
        }

        // 티어 갱신 및 디비전 갱신 (시즌 디비전은 유지)
        rating.updateTierAndDivision(tier);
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
        return StreakInfoDto.of(
                rating.getStreak(),
                Rating.currentServiceDate(),
                getCurrentSeason().orElse(null));
    }
}
