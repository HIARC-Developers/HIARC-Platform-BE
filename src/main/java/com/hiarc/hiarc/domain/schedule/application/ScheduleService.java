package com.hiarc.hiarc.domain.schedule.application;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.*;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.rating.application.RatingQueryService;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.schedule.dto.RatingScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.ScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.request.ScheduleRequestParam;
import com.hiarc.hiarc.domain.schedule.dto.response.DayScheduleResponse;
import com.hiarc.hiarc.domain.schedule.dto.response.UpcomingScheduleResponse;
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
    private final RatingQueryService ratingQueryService;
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

        RatingScheduleDto rating = RatingScheduleDto.of(
                ratingQueryService.getCurrentSeason().orElse(null),
                ratingQueryService.getCurrentEvent().orElse(null));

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
