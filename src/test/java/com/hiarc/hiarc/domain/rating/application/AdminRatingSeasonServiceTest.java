package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV3Repository;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.dto.request.RatingSeasonCreateRequest;
import com.hiarc.hiarc.domain.rating.dto.request.RatingSeasonUpdateRequest;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDate;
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
 * {@link AdminRatingSeasonService} 가드절 단위 테스트.
 *
 * <p>시즌 생성/수정 시 기간 역전·현재 이전·학기 범위·겹침·상태별 수정 제한 등 RATING_SEASON 계열 에러를 검증한다. 시즌 상태는 dateTimeRange 로부터
 * 파생되므로 상대 시각으로 IN_PROGRESS/CLOSED 시즌을 구성한다. 학기 범위가 필요한 케이스는 Semester 를 목킹해 getStartDate/getEndDate 를 제어한다.
 */
@ExtendWith(MockitoExtension.class)
class AdminRatingSeasonServiceTest {

    private static final Long SEMESTER_ID = 1L;
    private static final Long SEASON_ID = 2L;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SeasonRepository seasonRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private SeasonScoreV3Repository seasonScoreV3Repository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @InjectMocks
    private AdminRatingSeasonService service;

    private RatingSeasonCreateRequest createRequest(Long semesterId, LocalDateTime start, LocalDateTime end) {
        return new RatingSeasonCreateRequest(semesterId, "시즌", start, end);
    }

    private Semester semesterSpanning(LocalDate start, LocalDate end) {
        Semester semester = mock(Semester.class);
        when(semester.getStartDate()).thenReturn(start);
        when(semester.getEndDate()).thenReturn(end);
        return semester;
    }

    /**
     * createRatingSeason 은 {@code Optional.ofNullable(semesterId).map(...).orElse(getCurrentSemester().orElseThrow())}
     * 구조라 orElse 인자가 (semesterId 가 있어도) 항상 eager 평가된다. 따라서 semesterId 지정 경로 테스트에서도
     * getCurrentSemester 가 호출되므로 present 로 스터빙해 조기 예외를 막는다.
     */
    private void allowEagerCurrentSemester() {
        when(semesterQueryService.getCurrentSemester())
                .thenReturn(Optional.of(Semester.createSemester(2099, SemesterType.FIRST)));
    }

    @Nested
    @DisplayName("createRatingSeason()")
    class CreateRatingSeason {

        @Test
        @DisplayName("지정한 학기가 없으면 SEMESTER_NOT_FOUND")
        void semesterNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.createRatingSeason(createRequest(
                            SEMESTER_ID,
                            LocalDateTime.now().plusDays(1),
                            LocalDateTime.now().plusDays(2))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("학기 미지정이고 현재 학기도 없으면 SEMESTER_NOT_FOUND")
        void noCurrentSemester() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.createRatingSeason(createRequest(
                            null,
                            LocalDateTime.now().plusDays(1),
                            LocalDateTime.now().plusDays(2))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("시작이 종료 이후이면 RATING_SEASON_START_AFTER_END")
        void startAfterEnd() {
            allowEagerCurrentSemester();
            when(semesterRepository.findById(SEMESTER_ID))
                    .thenReturn(Optional.of(Semester.createSemester(2026, SemesterType.FIRST)));

            assertThatThrownBy(() -> service.createRatingSeason(createRequest(
                            SEMESTER_ID,
                            LocalDateTime.now().plusDays(2),
                            LocalDateTime.now().plusDays(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_START_AFTER_END);
        }

        @Test
        @DisplayName("시작이 현재 이전이면 RATING_SEASON_START_BEFORE_NOW")
        void startBeforeNow() {
            allowEagerCurrentSemester();
            when(semesterRepository.findById(SEMESTER_ID))
                    .thenReturn(Optional.of(Semester.createSemester(2026, SemesterType.FIRST)));

            assertThatThrownBy(() -> service.createRatingSeason(createRequest(
                            SEMESTER_ID,
                            LocalDateTime.now().minusDays(1),
                            LocalDateTime.now().plusDays(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_START_BEFORE_NOW);
        }

        @Test
        @DisplayName("시즌 기간이 학기 범위를 벗어나면 RATING_SEASON_NOT_IN_SEMESTER")
        void notInSemester() {
            // 학기 종료가 오늘 → 시즌 종료(며칠 뒤)가 학기 밖
            allowEagerCurrentSemester();
            Semester semester = semesterSpanning(LocalDate.now().minusYears(1), LocalDate.now());
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));

            assertThatThrownBy(() -> service.createRatingSeason(createRequest(
                            SEMESTER_ID,
                            LocalDateTime.now().plusDays(1),
                            LocalDateTime.now().plusDays(5))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_NOT_IN_SEMESTER);
        }

        @Test
        @DisplayName("기간이 다른 시즌과 겹치면 RATING_SEASON_OVERLAP")
        void overlap() {
            allowEagerCurrentSemester();
            Semester semester = semesterSpanning(
                    LocalDate.now().minusYears(1), LocalDate.now().plusYears(1));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(seasonRepository.existsOverlap(any(), any(), eq(semester))).thenReturn(true);

            assertThatThrownBy(() -> service.createRatingSeason(createRequest(
                            SEMESTER_ID,
                            LocalDateTime.now().plusDays(1),
                            LocalDateTime.now().plusDays(2))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_OVERLAP);
        }

        @Test
        @DisplayName("유효한 요청이면 시즌과 승인 학회원 전원의 시즌 점수 행을 저장한다 — 디비전은 비워 둔다")
        void validRequest_saves() {
            allowEagerCurrentSemester();
            Semester semester = semesterSpanning(
                    LocalDate.now().minusYears(1), LocalDate.now().plusYears(1));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(seasonRepository.existsOverlap(any(), any(), eq(semester))).thenReturn(false);
            SemesterMemberV3 a = SemesterMemberV3.createApprovedSemesterMember(semester, MemberFixture.regular(1L));
            SemesterMemberV3 b = SemesterMemberV3.createApprovedSemesterMember(semester, MemberFixture.regular(2L));
            when(semesterMemberV3Repository.findBySemesterAndApplicationStatusOrderById(
                            semester, ApplicationStatus.APPROVED))
                    .thenReturn(List.of(a, b));

            service.createRatingSeason(createRequest(
                    SEMESTER_ID,
                    LocalDateTime.now().plusDays(1),
                    LocalDateTime.now().plusDays(2)));

            verify(seasonRepository).save(any(Season.class));
            ArgumentCaptor<List<SeasonScoreV3>> captor = ArgumentCaptor.captor();
            verify(seasonScoreV3Repository).saveAll(captor.capture());
            assertThat(captor.getValue())
                    .extracting(SeasonScoreV3::getSemesterMember)
                    .containsExactly(a, b);
            assertThat(captor.getValue()).allSatisfy(score -> {
                assertThat(score.getScore()).isZero();
                assertThat(score.getDivision()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("updateRatingSeason()")
    class UpdateRatingSeason {

        @Test
        @DisplayName("시즌이 없으면 RATING_SEASON_NOT_FOUND")
        void seasonNotFound() {
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                            service.updateRatingSeason(SEASON_ID, new RatingSeasonUpdateRequest("설명", null, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_NOT_FOUND);
        }

        @Test
        @DisplayName("진행중 시즌의 시작일을 바꾸려 하면 RATING_SEASON_IN_PROGRESS_DATE_UNMODIFIABLE")
        void inProgressStartUnmodifiable() {
            Season inProgress = Season.createSeason(
                    "진행중",
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now().plusDays(1),
                    Semester.createSemester(2026, SemesterType.FIRST));
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(inProgress));

            assertThatThrownBy(() -> service.updateRatingSeason(
                            SEASON_ID,
                            new RatingSeasonUpdateRequest(
                                    null, LocalDateTime.now().plusDays(2), null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_IN_PROGRESS_DATE_UNMODIFIABLE);
        }

        @Test
        @DisplayName("종료된 시즌의 일정을 바꾸려 하면 RATING_SEASON_CLOSED_DATE_UNMODIFIABLE")
        void closedDateUnmodifiable() {
            Season closed = Season.createSeason(
                    "종료",
                    LocalDateTime.now().minusDays(10),
                    LocalDateTime.now().minusDays(1),
                    Semester.createSemester(2026, SemesterType.FIRST));
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(closed));

            assertThatThrownBy(() -> service.updateRatingSeason(
                            SEASON_ID,
                            new RatingSeasonUpdateRequest(
                                    null, null, LocalDateTime.now().plusDays(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_CLOSED_DATE_UNMODIFIABLE);
        }

        @Test
        @DisplayName("시즌 기간을 줄여 소속 이벤트가 밖으로 밀려나면 RATING_SEASON_HAS_EVENT_OUTSIDE")
        void hasEventOutsideNewRange() {
            Season preparing = Season.createSeason(
                    "준비중",
                    LocalDateTime.now().plusDays(1),
                    LocalDateTime.now().plusDays(10),
                    semesterSpanning(
                            LocalDate.now().minusYears(1), LocalDate.now().plusYears(1)));
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(preparing));
            when(seasonRepository.existsOverlapExcludeSelf(any(), any(), any(), any()))
                    .thenReturn(false);
            when(eventRepository.existsOutsideRange(any(), any(), eq(preparing)))
                    .thenReturn(true);

            assertThatThrownBy(() -> service.updateRatingSeason(
                            SEASON_ID,
                            new RatingSeasonUpdateRequest(
                                    null, null, LocalDateTime.now().plusDays(5))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_HAS_EVENT_OUTSIDE);
        }

        @Test
        @DisplayName("소속 이벤트가 새 기간 안에 있으면 수정된다")
        void updatesWhenEventsInsideNewRange() {
            Season preparing = Season.createSeason(
                    "준비중",
                    LocalDateTime.now().plusDays(1),
                    LocalDateTime.now().plusDays(10),
                    semesterSpanning(
                            LocalDate.now().minusYears(1), LocalDate.now().plusYears(1)));
            LocalDateTime newEnd = LocalDateTime.now().plusDays(5);
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(preparing));
            when(seasonRepository.existsOverlapExcludeSelf(any(), any(), any(), any()))
                    .thenReturn(false);
            when(eventRepository.existsOutsideRange(any(), any(), eq(preparing)))
                    .thenReturn(false);

            service.updateRatingSeason(SEASON_ID, new RatingSeasonUpdateRequest(null, null, newEnd));

            assertThat(preparing.getDateTimeRange().getEndDateTime()).isEqualTo(newEnd);
        }

        @Test
        @DisplayName("설명만 바꾸는 수정은 이벤트 포함 검사를 건너뛴다")
        void descriptionOnlySkipsEventCheck() {
            Season preparing = Season.createSeason(
                    "준비중",
                    LocalDateTime.now().plusDays(1),
                    LocalDateTime.now().plusDays(10),
                    semesterSpanning(
                            LocalDate.now().minusYears(1), LocalDate.now().plusYears(1)));
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(preparing));
            when(seasonRepository.existsOverlapExcludeSelf(any(), any(), any(), any()))
                    .thenReturn(false);

            service.updateRatingSeason(SEASON_ID, new RatingSeasonUpdateRequest("새 설명", null, null));

            verify(eventRepository, never()).existsOutsideRange(any(), any(), any());
        }

        @Test
        @DisplayName("진행중 시즌의 종료일을 현재 이전으로 바꾸면 RATING_SEASON_END_BEFORE_NOW")
        void inProgressEndBeforeNow() {
            Season inProgress = Season.createSeason(
                    "진행중",
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now().plusDays(1),
                    Semester.createSemester(2026, SemesterType.FIRST));
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.of(inProgress));

            assertThatThrownBy(() -> service.updateRatingSeason(
                            SEASON_ID,
                            new RatingSeasonUpdateRequest(
                                    null, null, LocalDateTime.now().minusHours(1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_END_BEFORE_NOW);
        }
    }

    @Nested
    @DisplayName("단순 조회 가드")
    class SimpleGuards {

        @Test
        @DisplayName("getRatingSeason - 없으면 RATING_SEASON_NOT_FOUND")
        void getRatingSeason_notFound() {
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getRatingSeason(SEASON_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_NOT_FOUND);
        }

        @Test
        @DisplayName("getRatingSeasonRanking - 없으면 RATING_SEASON_NOT_FOUND")
        void getRatingSeasonRanking_notFound() {
            when(seasonRepository.findById(SEASON_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getRatingSeasonRanking(SEASON_ID, 1))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_SEASON_NOT_FOUND);
        }
    }
}
