package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.request.RatingEventCreateRequest;
import com.hiarc.hiarc.domain.rating.dto.request.RatingEventUpdateRequest;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link AdminRatingEventService} 가드절 단위 테스트.
 *
 * <p>이벤트 생성/수정 시 기간 역전·현재 이전·시즌 범위·겹침·상태별 수정 제한 등 RATING_EVENT 계열 에러를 검증한다. 이벤트/시즌 상태는 dateTimeRange 로부터
 * 파생되므로 상대 시각으로 구성한다. 시즌 기간은 실제 Season 엔티티(넓은/좁은 범위)로 제어한다.
 */
@ExtendWith(MockitoExtension.class)
class AdminRatingEventServiceTest {

    private static final Long SEASON_ID = 1L;
    private static final Long EVENT_ID = 2L;

    @Mock
    private SeasonRepository seasonRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private EventScoreV3Repository eventScoreV3Repository;

    @Mock
    private RatingQueryService ratingQueryService;

    @Mock
    private SemesterRepository semesterRepository;

    @InjectMocks
    private AdminRatingEventService service;

    private final Semester semester = Semester.createSemester(2026, SemesterType.FIRST);

    /** 지정 기간을 가진 실제 Season. */
    private Season season(LocalDateTime start, LocalDateTime end) {
        return Season.createSeason("시즌", start, end, semester);
    }

    private Season wideSeason() {
        return season(LocalDateTime.now().minusMonths(6), LocalDateTime.now().plusMonths(6));
    }

    private RatingEventCreateRequest createRequest(LocalDateTime start, LocalDateTime end) {
        return new RatingEventCreateRequest(SEASON_ID, "이벤트", 2, start, end);
    }

    @Nested
    @DisplayName("createRatingEvent()")
    class CreateRatingEvent {

        @Test
        @DisplayName("시즌이 없으면 RATING_SEASON_NOT_FOUND")
        void seasonNotFound() {
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.createRatingEvent(createRequest(
                            LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_NOT_FOUND);
        }

        @Test
        @DisplayName("시작이 종료 이후이면 RATING_EVENT_START_AFTER_END")
        void startAfterEnd() {
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(wideSeason()));

            assertThatThrownBy(() -> service.createRatingEvent(createRequest(
                            LocalDateTime.now().plusDays(2), LocalDateTime.now().plusDays(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_START_AFTER_END);
        }

        @Test
        @DisplayName("시작이 현재 이전이면 RATING_EVENT_START_BEFORE_NOW")
        void startBeforeNow() {
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(wideSeason()));

            assertThatThrownBy(() -> service.createRatingEvent(createRequest(
                            LocalDateTime.now().minusDays(1),
                            LocalDateTime.now().plusDays(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_START_BEFORE_NOW);
        }

        @Test
        @DisplayName("이벤트 기간이 시즌 범위를 벗어나면 RATING_EVENT_NOT_IN_SEASON")
        void notInSeason() {
            // 시즌 종료가 내일 → 이벤트 종료(5일 뒤)가 시즌 밖
            when(seasonRepository.findById(SEASON_ID))
                    .thenReturn(Optional.of(season(
                            LocalDateTime.now().minusDays(1),
                            LocalDateTime.now().plusDays(1))));

            assertThatThrownBy(() -> service.createRatingEvent(createRequest(
                            LocalDateTime.now().plusHours(1),
                            LocalDateTime.now().plusDays(5))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_NOT_IN_SEASON);
        }

        @Test
        @DisplayName("기간이 다른 이벤트와 겹치면 RATING_EVENT_OVERLAP")
        void overlap() {
            Season season = wideSeason();
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(season));
            when(eventRepository.existsOverlap(any(), any(), eq(season))).thenReturn(true);

            assertThatThrownBy(() -> service.createRatingEvent(createRequest(
                            LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_OVERLAP);
        }

        @Test
        @DisplayName("유효한 요청이면 이벤트를 저장한다")
        void validRequest_saves() {
            Season season = wideSeason();
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(season));
            when(eventRepository.existsOverlap(any(), any(), eq(season))).thenReturn(false);

            SemesterMemberV3 a =
                    SemesterMemberV3.createApprovedSemesterMember(season.getSemester(), MemberFixture.regular(1L));
            when(semesterMemberV3Repository.findBySemesterAndApplicationStatusOrderById(
                            season.getSemester(), ApplicationStatus.APPROVED))
                    .thenReturn(List.of(a));

            service.createRatingEvent(createRequest(
                    LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2)));

            verify(eventRepository).save(any(Event.class));
            ArgumentCaptor<List<EventScoreV3>> captor = ArgumentCaptor.captor();
            verify(eventScoreV3Repository).saveAll(captor.capture());
            assertThat(captor.getValue()).singleElement().satisfies(score -> {
                assertThat(score.getSemesterMember()).isSameAs(a);
                assertThat(score.getScore()).isZero();
            });
        }
    }

    @Nested
    @DisplayName("updateRatingEvent()")
    class UpdateRatingEvent {

        @Test
        @DisplayName("이벤트가 없으면 RATING_EVENT_NOT_FOUND")
        void eventNotFound() {
            when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                            service.updateRatingEvent(EVENT_ID, new RatingEventUpdateRequest("설명", 3, null, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_NOT_FOUND);
        }

        @Test
        @DisplayName("진행중 이벤트의 시작일을 바꾸려 하면 RATING_EVENT_IN_PROGRESS_DATE_UNMODIFIABLE")
        void inProgressStartUnmodifiable() {
            Event inProgress = Event.createEvent(
                    "진행중",
                    2,
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now().plusDays(1),
                    wideSeason());
            when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(inProgress));

            assertThatThrownBy(() -> service.updateRatingEvent(
                            EVENT_ID,
                            new RatingEventUpdateRequest(
                                    null, null, LocalDateTime.now().plusDays(2), null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_IN_PROGRESS_DATE_UNMODIFIABLE);
        }

        @Test
        @DisplayName("종료된 이벤트의 일정을 바꾸려 하면 RATING_EVENT_CLOSED_DATE_UNMODIFIABLE")
        void closedDateUnmodifiable() {
            Event closed = Event.createEvent(
                    "종료",
                    2,
                    LocalDateTime.now().minusDays(10),
                    LocalDateTime.now().minusDays(1),
                    wideSeason());
            when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(closed));

            assertThatThrownBy(() -> service.updateRatingEvent(
                            EVENT_ID,
                            new RatingEventUpdateRequest(
                                    null, null, null, LocalDateTime.now().plusDays(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_CLOSED_DATE_UNMODIFIABLE);
        }

        @Test
        @DisplayName("진행중 이벤트의 종료일을 현재 이전으로 바꾸면 RATING_EVENT_END_BEFORE_NOW")
        void inProgressEndBeforeNow() {
            Event inProgress = Event.createEvent(
                    "진행중",
                    2,
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now().plusDays(1),
                    wideSeason());
            when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(inProgress));

            assertThatThrownBy(() -> service.updateRatingEvent(
                            EVENT_ID,
                            new RatingEventUpdateRequest(
                                    null, null, null, LocalDateTime.now().minusHours(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_END_BEFORE_NOW);
        }
    }

    @Nested
    @DisplayName("단순 조회 가드")
    class SimpleGuards {

        @Test
        @DisplayName("getRatingEvent - 없으면 RATING_EVENT_NOT_FOUND")
        void getRatingEvent_notFound() {
            when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getRatingEvent(EVENT_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_NOT_FOUND);
        }

        @Test
        @DisplayName("getRatingEventRanking - 없으면 RATING_EVENT_NOT_FOUND")
        void getRatingEventRanking_notFound() {
            when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getRatingEventRanking(EVENT_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_EVENT_NOT_FOUND);
        }
    }
}
