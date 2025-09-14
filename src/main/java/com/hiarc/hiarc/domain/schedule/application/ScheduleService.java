package com.hiarc.hiarc.domain.schedule.application;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.*;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.schedule.dto.RatingScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.ScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.request.ScheduleRequestParam;
import com.hiarc.hiarc.domain.schedule.dto.response.DayScheduleResponse;
import com.hiarc.hiarc.domain.schedule.dto.response.UpcomingScheduleResponse;
import com.hiarc.hiarc.global.util.RatingUtil;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final AnnouncementRepository announcementRepository;
    private final RatingUtil ratingUtil;
    private final SeasonRepository seasonRepository;
    private final EventRepository eventRepository;

    @Transactional(readOnly = true)
    public List<DayScheduleResponse> getSchedule(ScheduleRequestParam request) {
        LocalDate median = Optional.ofNullable(request.median()).orElse(LocalDate.now());
        Integer range = request.range();

        LocalDate startDate = median.minusDays(range / 2);
        LocalDate endDate = median.plusDays(range / 2);

        LocalDateTime startDateTime = median.minusDays(range / 2).atTime(LocalTime.MIN);
        LocalDateTime endDateTime = median.plusDays(range / 2).atTime(LocalTime.of(23, 59, 59, 999_999_000));

        Map<LocalDate, DayScheduleResponse> scheduleMap = new HashMap<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            scheduleMap.put(date, new DayScheduleResponse(date, new ArrayList<>()));
        }

        // Todo: Rating 로직은 schedules 필드에 병합한다.
        for (Season season : seasonRepository.findAllSeasonBetween(startDateTime, endDateTime)) {
            LocalDate seasonStart = season.getDateTimeRange().getStartDateTime().toLocalDate();
            LocalDate seasonEnd = season.getDateTimeRange().getEndDateTime().toLocalDate();

            for (LocalDate date = seasonStart; !date.isAfter(seasonEnd); date = date.plusDays(1)) {
                if (date.isBefore(startDate) || date.isAfter(endDate)) {
                    continue;
                }
                DayScheduleResponse response = scheduleMap.get(date);
                response.schedules().add(ScheduleDto.fromSeason(season));
            }
        }

        for (Event event : eventRepository.findAllEventBetween(startDateTime, endDateTime)) {
            LocalDate eventStart = event.getDateTimeRange().getStartDateTime().toLocalDate();
            LocalDate eventEnd = event.getDateTimeRange().getEndDateTime().toLocalDate();

            for (LocalDate date = eventStart; !date.isAfter(eventEnd); date = date.plusDays(1)) {
                if (date.isBefore(startDate) || date.isAfter(endDate)) {
                    continue;
                }
                DayScheduleResponse response = scheduleMap.get(date);
                response.schedules().add(ScheduleDto.fromEvent(event));
            }
        }

        // Schedule Form & Not Schedule Form 한번에 조회
        List<Announcement> announcements =
                announcementRepository.findPublicScheduleByDateTimeBetween(startDateTime, endDateTime);
        for (Announcement announcement : announcements) {
            LocalDate key = announcement.getScheduleStartAt() != null
                    ? announcement.getScheduleStartAt().toLocalDate()
                    : announcement.getCreatedAt().toLocalDate();
            DayScheduleResponse response = scheduleMap.get(key);
            response.schedules().add(ScheduleDto.from(announcement));
        }

        return scheduleMap.values().stream()
                .sorted(Comparator.comparing(DayScheduleResponse::date))
                .toList();
    }

    /**
     * 메인 페이지 - 다가오는 소식, 외부 소식
     * 일시 기준 미래 최대 10개 조회 -> 조회 결과 n개
     * 일시, 작성일 기준 과거(현재 포함) 20 - n개 조회
     */
    @Transactional(readOnly = true)
    public UpcomingScheduleResponse getUpcomingSchedule() {
        LocalDateTime now = LocalDateTime.now();

        // Todo: Rating 로직
        RatingScheduleDto rating = RatingScheduleDto.of(
                ratingUtil.getCurrentSeason().orElse(null),
                ratingUtil.getCurrentEvent().orElse(null));

        List<Announcement> futureSchedules =
                announcementRepository.findPublicScheduleAtFutureExclude(now, EXTERNAL, PageRequest.of(0, 10));

        Collections.reverse(futureSchedules);

        int remainCount = 20 - futureSchedules.size();

        List<Announcement> pastSchedules =
                announcementRepository.findPublicScheduleAtPastExclude(now, EXTERNAL, PageRequest.of(0, remainCount));

        return UpcomingScheduleResponse.of(rating, futureSchedules, pastSchedules);
    }

    @Transactional(readOnly = true)
    public List<ScheduleDto> getExternalSchedule() {
        LocalDateTime now = LocalDateTime.now();

        List<Announcement> futureSchedules =
                announcementRepository.findPublicScheduleAtFutureInclude(now, EXTERNAL, PageRequest.of(0, 10));

        Collections.reverse(futureSchedules);

        int remainCount = 20 - futureSchedules.size();

        List<Announcement> pastSchedules =
                announcementRepository.findPublicScheduleAtPastInclude(now, EXTERNAL, PageRequest.of(0, remainCount));

        return Stream.concat(futureSchedules.stream(), pastSchedules.stream())
                .map(ScheduleDto::from)
                .toList();
    }
}
