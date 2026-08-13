package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingRecordDto;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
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
    private final SeasonScoreV2Repository seasonScoreV2Repository;
    private final EventScoreV2Repository eventScoreV2Repository;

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

    // --- v2 ---
    //
    // 구 메서드와 나란히 둔다. 호출자 전환은 M3-4 이고, 그 뒤 구 메서드는 참조가 0 이 된다.

    /**
     * 프로필의 레이팅 블록 — v2.
     *
     * <p>{@code @Transactional} 이 {@code readOnly} 가 <b>아니어야 한다.</b> 랭킹 lazy-fill 이 이 트랜잭션 안에서 값을 바꾸고,
     * 더티 체킹으로 저장된다. 읽기 요청 중 쓰기라는 성격은 구 코드에서 그대로 가져온 것이다.
     *
     * <p>전환 직후에는 v2 데이터가 없어 <b>역대 기록이 빈 목록</b>이다(D11). 구 {@code season_score} 는 아카이브로 남지만 여기서 읽지 않는다.
     */
    @Transactional
    public MemberRatingDto getMemberRatingDto(RatingV2 rating) {
        Member member = rating.getMember();

        Integer currentSeasonScore = getCurrentSeason()
                .flatMap(season -> seasonScoreV2Repository.findBySeasonAndMember(season, member))
                .map(SeasonScoreV2::getScore)
                .orElse(null);

        List<SeasonScoreV2> closedSeasonScores = seasonScoreV2Repository.findAllByMember(member).stream()
                .filter(seasonScore -> seasonScore.getSeason().getSeasonStatus() == ActiveStatus.CLOSED)
                .toList();

        return new MemberRatingDto(
                currentSeasonScore,
                rating.getTotalScore(),
                rating.getDailyScore(),
                getMemberTop10RatingRecordsV2(closedSeasonScores));
    }

    @Transactional
    public StreakInfoDto getStreakInfoDto(RatingV2 rating) {
        return StreakInfoDto.of(rating.getStreak(), getCurrentSeason().orElse(null));
    }

    private List<MemberRatingRecordDto> getMemberTop10RatingRecordsV2(List<SeasonScoreV2> seasonScores) {
        List<MemberRatingRecordDto> records = new ArrayList<>();
        for (SeasonScoreV2 seasonScore : seasonScores) {
            if (seasonScore.getRanking() == null) {
                updateSeasonRankingV2(seasonScore.getSeason(), seasonScore.getDivision());
            }
            if (seasonScore.getRanking() != null && seasonScore.getRanking() <= 10) {
                records.add(MemberRatingRecordDto.from(seasonScore));
            }
        }
        return records;
    }

    /**
     * 시즌 디비전 랭킹 lazy-fill — v2. 동점 동순위 규칙은 구 코드 그대로다(같은 점수면 같은 등수, 다음 등수는 건너뛴다).
     *
     * <p>{@code division} 이 {@code null} 인 점수는 건너뛴다. 디비전 스냅샷이 아직 확정되지 않은 행이라 어느 랭킹에 속하는지 알 수 없다.
     */
    private void updateSeasonRankingV2(Season season, Division division) {
        if (division == null) {
            return;
        }
        assignDenseRanking(
                seasonScoreV2Repository.findAllBySeasonAndDivisionOrderByScoreDesc(season, division),
                SeasonScoreV2::getScore,
                SeasonScoreV2::updateRanking);
    }

    /**
     * 종료된 이벤트의 랭킹을 첫 조회 시 채운다 (D14).
     *
     * <p><b>구 {@code EventScore} 에는 이 경로가 없었다.</b> {@code ranking} 필드는 있는데 채우는 곳이 어디에도 없어 영구히
     * {@code null} 인 dead column 이었다. v2 는 시즌과 같은 방식으로 지연 채움한다.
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
        List<EventScoreV2> eventScores = eventScoreV2Repository.findAllByEventOrderByScoreDesc(event);
        if (eventScores.stream().noneMatch(eventScore -> eventScore.getRanking() == null)) {
            return;
        }
        assignDenseRanking(eventScores, EventScoreV2::getScore, EventScoreV2::updateRanking);
    }

    /**
     * 점수 내림차순 목록에 등수를 매긴다. <b>동점은 같은 등수</b>이고 그만큼 다음 등수를 건너뛴다(1, 2, 2, 4).
     *
     * <p>구 {@code updateSeasonRanking} 의 로직을 시즌·이벤트가 함께 쓰도록 뽑았다 — 두 벌로 두면 한쪽만 고쳐질 수 있다.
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
