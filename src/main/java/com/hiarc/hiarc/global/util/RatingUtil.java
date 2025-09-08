package com.hiarc.hiarc.global.util;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.solvedac.SolvedAcService;
import com.hiarc.hiarc.global.solvedac.dto.SolvedProblemDto;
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

        // totalSolved 다르면 하이팅 점수 갱신 작업 해야 함.

        // 점수차이 분석

        // dailyScore, totalScore 갱신

        // Season 중이라면 SeasonScore 갱신
        // Event 중이라면 EventScore 갱신
    }

    @Transactional
    public void updateRatingTier(String bojHandle, Tier tier) {
        Member member = memberRepository
                .findByBojHandle(bojHandle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Rating rating = member.getRating();
        // initialized 안되어있었다면 initialize. 시즌중이라면, initialized 안된 회원에 한해서 division 바뀔 수 있음.
        if (!rating.isTierUpdateActivated()) {
            Optional<Season> currentSeasonOpt = getCurrentSeason();
            if (currentSeasonOpt.isPresent()) {
                Season currentSeason = currentSeasonOpt.get();
                seasonScoreRepository
                        .findByRatingAndSeason(rating, currentSeason)
                        .orElseThrow(() -> new GeneralException(ErrorStatus.SEASON_NOT_FOUND));
            }
        }
        // 티어 갱신 및 디비전 갱신 (시즌 디비전은 유지)
        rating.updateTier(tier);
    }
}
