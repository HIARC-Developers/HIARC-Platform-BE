package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingRecordDto;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV3Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 레이팅 조회와, 종료된 시즌·이벤트의 랭킹 지연 채움 담당 */
@Service
@RequiredArgsConstructor
public class RatingQueryService {

    private final SeasonRepository seasonRepository;
    private final EventRepository eventRepository;
    private final RatingV3Repository ratingV3Repository;
    private final SeasonScoreV3Repository seasonScoreV3Repository;
    private final EventScoreV3Repository eventScoreV3Repository;

    @Transactional(readOnly = true)
    public Optional<Season> getCurrentSeason() {
        return seasonRepository.findAll().stream().filter(Season::isInProgress).findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Event> getCurrentEvent() {
        return eventRepository.findAll().stream().filter(Event::isInProgress).findFirst();
    }

    /** 갱신 큐가 아직 처리하지 않은 회원은 빈 값 */
    @Transactional(readOnly = true)
    public Optional<RatingV3> findRating(MemberV3 member) {
        return ratingV3Repository.findByMember(member);
    }

    /**
     * 랭킹 지연 채움이 이 트랜잭션의 더티 체킹으로 저장되므로 {@code readOnly} 금지.
     * 역대 기록은 {@code season_score_v3} 만 조회. {@code season_score_v2} 는 구 회원의 아카이브라 새 회원에게 연결 불가
     */
    @Transactional
    public MemberRatingDto getMemberRatingDto(RatingV3 rating) {
        MemberV3 member = rating.getMember();

        Integer currentSeasonScore = getCurrentSeason()
                .flatMap(season -> seasonScoreV3Repository.findBySeasonAndMember(season, member))
                .map(SeasonScoreV3::getScore)
                .orElse(null);

        List<SeasonScoreV3> closedSeasonScores = seasonScoreV3Repository.findAllByMember(member).stream()
                .filter(seasonScore -> seasonScore.getSeason().getSeasonStatus() == ActiveStatus.CLOSED)
                .toList();

        return new MemberRatingDto(
                currentSeasonScore,
                rating.getTotalScore(),
                rating.getDailyScore(),
                getMemberTop10RatingRecords(closedSeasonScores));
    }

    @Transactional
    public StreakInfoDto getStreakInfoDto(RatingV3 rating) {
        return StreakInfoDto.of(rating.getStreak(), getCurrentSeason().orElse(null));
    }

    private List<MemberRatingRecordDto> getMemberTop10RatingRecords(List<SeasonScoreV3> seasonScores) {
        List<MemberRatingRecordDto> records = new ArrayList<>();
        for (SeasonScoreV3 seasonScore : seasonScores) {
            if (seasonScore.getRanking() == null) {
                updateSeasonRanking(seasonScore.getSeason(), seasonScore.getDivision());
            }
            if (seasonScore.getRanking() != null && seasonScore.getRanking() <= 10) {
                records.add(MemberRatingRecordDto.from(seasonScore));
            }
        }
        return records;
    }

    /** 시즌 디비전 랭킹 지연 채움. 디비전 스냅샷이 확정되지 않은 점수는 소속 랭킹을 알 수 없어 제외 */
    private void updateSeasonRanking(Season season, Division division) {
        if (division == null) {
            return;
        }
        assignDenseRanking(
                seasonScoreV3Repository.findAllBySeasonAndDivisionOrderByScoreDesc(season, division),
                SeasonScoreV3::getScore,
                SeasonScoreV3::updateRanking);
    }

    /**
     * 종료된 이벤트의 랭킹을 첫 조회 때 채움. 종료 전에는 점수가 계속 변해 조회마다 전량을 다시 쓰게 되므로 제외.
     * 종료 뒤에는 점수가 바뀌지 않으므로 이미 채워진 랭킹은 재계산하지 않음
     */
    @Transactional
    public void fillEventRankingIfClosed(Event event) {
        if (event == null || event.getEventStatus() != ActiveStatus.CLOSED) {
            return;
        }
        List<EventScoreV3> eventScores = eventScoreV3Repository.findAllByEventOrderByScoreDesc(event);
        if (eventScores.stream().noneMatch(eventScore -> eventScore.getRanking() == null)) {
            return;
        }
        assignDenseRanking(eventScores, EventScoreV3::getScore, EventScoreV3::updateRanking);
    }

    /** 동점은 같은 등수, 다음 등수는 그만큼 건너뜀(1, 2, 2, 4). 시즌과 이벤트의 규칙이 갈라지지 않도록 함께 사용 */
    private <T> void assignDenseRanking(
            List<T> scoresOrderedDesc, java.util.function.ToIntFunction<T> scoreOf, RankingSetter<T> setRanking) {
        int ranking = 1;
        int prevScore = Integer.MIN_VALUE; // 존재할 수 없는 점수 값
        int count = 0;

        for (T score : scoresOrderedDesc) {
            count++;
            if (scoreOf.applyAsInt(score) != prevScore) {
                ranking = count;
                prevScore = scoreOf.applyAsInt(score);
            }
            setRanking.accept(score, ranking);
        }
    }

    @FunctionalInterface
    private interface RankingSetter<T> {
        void accept(T score, Integer ranking);
    }
}
