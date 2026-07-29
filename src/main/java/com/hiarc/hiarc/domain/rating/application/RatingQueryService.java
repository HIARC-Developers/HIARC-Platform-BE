package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingRecordDto;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 레이팅 조회 애플리케이션 서비스 (구 global/util/RatingUtil 조회 계열 — M2-3에서 이동, RatingUtil 삭제). */
@Service
@RequiredArgsConstructor
public class RatingQueryService {

    private final SeasonRepository seasonRepository;
    private final SeasonScoreRepository seasonScoreRepository;
    private final EventRepository eventRepository;

    @Transactional(readOnly = true)
    public Optional<Season> getCurrentSeason() {
        return seasonRepository.findAll().stream().filter(Season::isInProgress).findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Event> getCurrentEvent() {
        return eventRepository.findAll().stream().filter(Event::isInProgress).findFirst();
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
    public StreakInfoDto getStreakInfoDto(Rating rating) {
        return StreakInfoDto.of(rating.getStreak(), getCurrentSeason().orElse(null));
    }

    private List<MemberRatingRecordDto> getMemberTop10RatingRecords(List<SeasonScore> seasonScores) {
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

    // 랭킹 미산정 시즌 점수의 지연 채움(lazy-fill) — 호출 트랜잭션(getMemberRatingDto) 안에서 변이가 일어난다.
    private void updateSeasonRanking(Season season, Division division) {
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
}
