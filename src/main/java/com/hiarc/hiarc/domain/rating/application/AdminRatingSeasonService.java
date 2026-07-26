package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.rating.dto.request.RatingSeasonCreateRequest;
import com.hiarc.hiarc.domain.rating.dto.request.RatingSeasonUpdateRequest;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingSeasonSimpleResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRatingSeasonService {

    private final SemesterRepository semesterRepository;
    private final SeasonRepository seasonRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SeasonScoreRepository seasonScoreRepository;
    private final SemesterQueryService semesterQueryService;

    @Transactional
    public void createRatingSeason(RatingSeasonCreateRequest request) {
        Semester semester = Optional.ofNullable(request.semesterId())
                .map(semesterId -> semesterRepository
                        .findById(semesterId)
                        .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND)))
                .orElse(semesterQueryService
                        .getCurrentSemester()
                        .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND)));

        validateSeasonRange(request.seasonStartAt(), request.seasonEndAt(), semester);

        if (seasonRepository.existsOverlap(request.seasonStartAt(), request.seasonEndAt(), semester)) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_OVERLAP);
        }

        Season season =
                Season.createSeason(request.description(), request.seasonStartAt(), request.seasonEndAt(), semester);
        seasonRepository.save(season);

        List<SeasonScore> seasonScores =
                semesterMemberRepository.findRatingsBySemester(semester, ApplicationStatus.APPROVED).stream()
                        .map(rating -> SeasonScore.createSeasonScore(season, rating))
                        .toList();

        seasonScoreRepository.saveAll(seasonScores);
    }

    @Transactional
    public void updateRatingSeason(Long seasonId, RatingSeasonUpdateRequest request) {
        Season season = seasonRepository
                .findById(seasonId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_SEASON_NOT_FOUND));

        validateSeasonUpdateRequest(request.seasonStartAt(), request.seasonEndAt(), season);

        LocalDateTime seasonStartAt = request.seasonStartAt() != null
                ? request.seasonStartAt()
                : season.getDateTimeRange().getStartDateTime();
        LocalDateTime seasonEndAt = request.seasonEndAt() != null
                ? request.seasonEndAt()
                : season.getDateTimeRange().getEndDateTime();

        if (season.getSeasonStatus() == ActiveStatus.PREPARING) {
            validateSeasonRange(seasonStartAt, seasonEndAt, season.getSemester());
        } else if (season.getSeasonStatus() == ActiveStatus.IN_PROGRESS) {
            validateInProgressSeasonRange(seasonStartAt, seasonEndAt, season.getSemester());
        }

        if (seasonRepository.existsOverlapExcludeSelf(seasonStartAt, seasonEndAt, season.getSemester(), season)) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_OVERLAP);
        }

        season.updateSeason(request.description(), seasonStartAt, seasonEndAt);
    }

    @Transactional(readOnly = true)
    public List<RatingSeasonSimpleResponse> getAllRatingSeasons(Long semesterId) {
        Semester semester = Optional.ofNullable(semesterId)
                .map(id -> semesterRepository
                        .findById(id)
                        .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND)))
                .orElse(null);

        return seasonRepository.findAllBySemester(semester).stream()
                .map(RatingSeasonSimpleResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public RatingSeasonSimpleResponse getRatingSeason(Long seasonId) {
        return seasonRepository
                .findById(seasonId)
                .map(RatingSeasonSimpleResponse::from)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_SEASON_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<RatingScoreRankingResponse> getRatingSeasonRanking(Long seasonId, Integer division) {
        Season season = seasonRepository
                .findById(seasonId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_SEASON_NOT_FOUND));

        Division div = Optional.ofNullable(division).map(Division::getDivision).orElse(null);

        return seasonScoreRepository.findDivisionRankingBySeason(div, season);
    }

    private void validateSeasonRange(LocalDateTime seasonStartAt, LocalDateTime seasonEndAt, Semester semester) {
        if (seasonStartAt.isAfter(seasonEndAt)) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_START_AFTER_END);
        }
        if (seasonStartAt.isBefore(LocalDateTime.now())) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_START_BEFORE_NOW);
        }
        if (seasonStartAt.isBefore(semester.getStartDate().atTime(LocalTime.MIN))
                || seasonEndAt.isAfter(semester.getEndDate().atTime(LocalTime.MAX))) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_NOT_IN_SEMESTER);
        }
    }

    private void validateInProgressSeasonRange(
            LocalDateTime seasonStartAt, LocalDateTime seasonEndAt, Semester semester) {
        if (seasonStartAt.isAfter(seasonEndAt)) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_START_AFTER_END);
        }
        if (seasonEndAt.isBefore(LocalDateTime.now())) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_END_BEFORE_NOW);
        }
        if (seasonStartAt.isBefore(semester.getStartDate().atTime(LocalTime.MIN))
                || seasonEndAt.isAfter(semester.getEndDate().atTime(LocalTime.MAX))) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_NOT_IN_SEMESTER);
        }
    }

    private void validateSeasonUpdateRequest(LocalDateTime requestStartAt, LocalDateTime requestEndAt, Season season) {
        if (season.getSeasonStatus() == ActiveStatus.IN_PROGRESS && requestStartAt != null) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_IN_PROGRESS_DATE_UNMODIFIABLE);
        }
        if (season.getSeasonStatus() == ActiveStatus.CLOSED && (requestStartAt != null || requestEndAt != null)) {
            throw new GeneralException(ErrorStatus.RATING_SEASON_CLOSED_DATE_UNMODIFIABLE);
        }
    }
}
