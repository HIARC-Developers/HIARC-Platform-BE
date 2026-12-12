package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.request.RatingEventCreateRequest;
import com.hiarc.hiarc.domain.rating.dto.request.RatingEventUpdateRequest;
import com.hiarc.hiarc.domain.rating.dto.response.RatingEventSimpleResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRatingEventService {

    private final SeasonRepository seasonRepository;
    private final EventRepository eventRepository;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final EventScoreV3Repository eventScoreV3Repository;
    private final RatingQueryService ratingQueryService;
    private final SemesterRepository semesterRepository;

    @Transactional
    public void createRatingEvent(RatingEventCreateRequest request) {
        Season season = seasonRepository
                .findById(request.seasonId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_SEASON_NOT_FOUND));

        validateEventRange(request.eventStartAt(), request.eventEndAt(), season);

        if (eventRepository.existsOverlap(request.eventStartAt(), request.eventEndAt(), season)) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_OVERLAP);
        }

        Event event = Event.createEvent(
                request.description(), request.scoreMultiplier(), request.eventStartAt(), request.eventEndAt(), season);
        eventRepository.save(event);

        // 시즌 생성과 같은 이유로 승인 학회원 전원의 이벤트 점수 행을 이벤트와 함께 만든다.
        List<EventScoreV3> eventScores =
                semesterMemberV3Repository
                        .findBySemesterAndApplicationStatusOrderById(season.getSemester(), ApplicationStatus.APPROVED)
                        .stream()
                        .map(semesterMember -> EventScoreV3.createFor(event, semesterMember))
                        .toList();
        eventScoreV3Repository.saveAll(eventScores);
    }

    @Transactional
    public void updateRatingEvent(Long eventId, RatingEventUpdateRequest request) {
        Event event = eventRepository
                .findById(eventId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_EVENT_NOT_FOUND));

        validateEventUpdateRequest(request.eventStartAt(), request.eventEndAt(), event);

        LocalDateTime eventStartAt = request.eventStartAt() != null
                ? request.eventStartAt()
                : event.getDateTimeRange().getStartDateTime();
        LocalDateTime eventEndAt = request.eventEndAt() != null
                ? request.eventEndAt()
                : event.getDateTimeRange().getEndDateTime();

        if (event.getEventStatus() == ActiveStatus.PREPARING) {
            validateEventRange(eventStartAt, eventEndAt, event.getSeason());
        } else if (event.getEventStatus() == ActiveStatus.IN_PROGRESS) {
            validateInProgressEventRange(eventStartAt, eventEndAt, event.getSeason());
        }

        if (eventRepository.existsOverlapExcludeSelf(eventStartAt, eventEndAt, event.getSeason(), event)) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_OVERLAP);
        }

        event.updateEvent(request.description(), request.scoreMultiplier(), eventStartAt, eventEndAt);
    }

    @Transactional(readOnly = true)
    public List<RatingEventSimpleResponse> getAllRatingEvents(Long semesterId, Long seasonId) {
        if (seasonId != null) {
            Season season = seasonRepository
                    .findById(seasonId)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_SEASON_NOT_FOUND));

            return eventRepository.findAllBySeason(season).stream()
                    .map(RatingEventSimpleResponse::from)
                    .toList();
        }

        Semester semester = Optional.ofNullable(semesterId)
                .map(id -> semesterRepository
                        .findById(id)
                        .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND)))
                .orElse(null);

        return eventRepository.findAllBySemester(semester).stream()
                .map(RatingEventSimpleResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public RatingEventSimpleResponse getRatingEvent(Long eventId) {
        return eventRepository
                .findById(eventId)
                .map(RatingEventSimpleResponse::from)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_EVENT_NOT_FOUND));
    }

    /** 종료된 이벤트면 랭킹을 채워 저장하므로 읽기 전용 트랜잭션이 아니다. 읽기 전용이면 채운 값이 플러시되지 않는다. */
    @Transactional
    public List<RatingScoreRankingResponse> getRatingEventRanking(Long eventId) {
        Event event = eventRepository
                .findById(eventId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_EVENT_NOT_FOUND));

        // 종료된 이벤트라면 이 조회가 랭킹을 채운다.
        ratingQueryService.fillEventRankingIfClosed(event);

        return eventScoreV3Repository.findRankingByEvent(event.getSeason(), event);
    }

    private void validateEventRange(LocalDateTime eventStartAt, LocalDateTime eventEndAt, Season season) {
        if (eventStartAt.isAfter(eventEndAt)) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_START_AFTER_END);
        }
        if (eventStartAt.isBefore(LocalDateTime.now())) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_START_BEFORE_NOW);
        }
        if (eventStartAt.isBefore(season.getDateTimeRange().getStartDateTime())
                || eventEndAt.isAfter(season.getDateTimeRange().getEndDateTime())) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_NOT_IN_SEASON);
        }
    }

    private void validateInProgressEventRange(LocalDateTime eventStartAt, LocalDateTime eventEndAt, Season season) {
        if (eventStartAt.isAfter(eventEndAt)) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_START_AFTER_END);
        }
        if (eventEndAt.isBefore(LocalDateTime.now())) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_END_BEFORE_NOW);
        }
        if (eventStartAt.isBefore(season.getDateTimeRange().getStartDateTime())
                || eventEndAt.isAfter(season.getDateTimeRange().getEndDateTime())) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_NOT_IN_SEASON);
        }
    }

    private void validateEventUpdateRequest(LocalDateTime requestStartAt, LocalDateTime requestEndAt, Event event) {
        if (event.getEventStatus() == ActiveStatus.IN_PROGRESS && requestStartAt != null) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_IN_PROGRESS_DATE_UNMODIFIABLE);
        }
        if (event.getEventStatus() == ActiveStatus.CLOSED && (requestStartAt != null || requestEndAt != null)) {
            throw new GeneralException(ErrorStatus.RATING_EVENT_CLOSED_DATE_UNMODIFIABLE);
        }
    }
}
