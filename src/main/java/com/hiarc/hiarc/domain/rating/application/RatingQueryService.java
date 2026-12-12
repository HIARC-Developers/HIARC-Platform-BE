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

/** 레이팅 조회 애플리케이션 서비스. 현재 시즌·이벤트, 프로필 레이팅 블록, 종료된 시즌·이벤트 랭킹 지연 채움을 맡는다. */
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

    /** 회원의 레이팅. 갱신 큐가 아직 한 번도 처리하지 않은 회원은 비어 있다. */
    @Transactional(readOnly = true)
    public Optional<RatingV3> findRating(MemberV3 member) {
        return ratingV3Repository.findByMember(member);
    }

    /**
     * 프로필의 레이팅 블록.
     *
     * <p>{@code @Transactional} 이 {@code readOnly} 가 <b>아니어야 한다.</b> 랭킹 지연 채움이 이 트랜잭션 안에서 값을 바꾸고, 더티 체킹으로
     * 저장된다.
     *
     * <p>역대 기록은 {@code season_score_v3} 만 읽는다. 구 회원의 {@code season_score_v2} 는 아카이브로 남지만 새 회원에게 붙일 수 없다.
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

    /**
     * 시즌 디비전 랭킹 지연 채움. 같은 점수면 같은 등수이고 다음 등수는 건너뛴다.
     *
     * <p>{@code division} 이 {@code null} 인 점수는 건너뛴다. 디비전 스냅샷이 아직 확정되지 않은 행이라 어느 랭킹에 속하는지 알 수 없다.
     */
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
     * 종료된 이벤트의 랭킹을 첫 조회 때 채운다. 시즌과 같은 방식이다.
     *
     * <p>진행 중이거나 준비 중인 이벤트는 채우지 않는다 — 점수가 계속 변하는 동안의 등수는 의미가 없고, 매 조회마다 전량을 다시 쓰게 된다.
     *
     * <p>이미 채워져 있으면 아무 일도 하지 않는다. 이벤트가 끝난 뒤 점수가 바뀔 일이 없으므로 다시 계산할 이유도 없다.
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

    /**
     * 점수 내림차순 목록에 등수를 매긴다. <b>동점은 같은 등수</b>이고 그만큼 다음 등수를 건너뛴다(1, 2, 2, 4).
     *
     * <p>시즌·이벤트가 함께 쓴다. 두 벌로 두면 한쪽만 고쳐질 수 있다.
     */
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
