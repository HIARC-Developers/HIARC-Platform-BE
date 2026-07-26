package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScore;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.solvedac.dto.SolvedProblemDto;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 레이팅 점수 갱신 애플리케이션 서비스 (구 global/util/RatingUtil 점수 갱신 계열 — M2-2에서 이동). */
@Service
@RequiredArgsConstructor
public class RatingScoreService {

    private final MemberRepository memberRepository;
    private final SeasonRepository seasonRepository;
    private final SeasonScoreRepository seasonScoreRepository;
    private final EventRepository eventRepository;
    private final EventScoreRepository eventScoreRepository;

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

    // 현재 시즌/이벤트 조회 — RatingUtil을 주입하면 브릿지 위임과 순환이 생겨 한시적으로 내장.
    // M2-3에서 RatingQueryService로 응집 시 재검토.
    private Optional<Season> getCurrentSeason() {
        return seasonRepository.findAll().stream().filter(Season::isInProgress).findFirst();
    }

    private Optional<Event> getCurrentEvent() {
        return eventRepository.findAll().stream().filter(Event::isInProgress).findFirst();
    }
}
