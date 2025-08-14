package com.hiarc.hiarc.domain.schedule.application;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.*;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.schedule.dto.GeneralScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.StudyScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.request.ScheduleRequestParam;
import com.hiarc.hiarc.domain.schedule.dto.response.DayScheduleResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final AnnouncementRepository announcementRepository;

    public List<DayScheduleResponse> getSchedule(ScheduleRequestParam request) {
        LocalDate median = Optional.ofNullable(request.median()).orElse(LocalDate.now());
        Integer range = request.range();

        LocalDate startDate = median.minusDays(range / 2);
        LocalDate endDate = median.plusDays(range / 2);

        LocalDateTime startDateTime = median.minusDays(range / 2).atTime(LocalTime.MIN);
        LocalDateTime endDateTime = median.plusDays(range / 2).atTime(LocalTime.MAX);

        Map<LocalDate, DayScheduleResponse> scheduleMap = new HashMap<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            scheduleMap.put(
                    date, new DayScheduleResponse(date, new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        }

        // Todo: Rating 로직

        // Not Application Form
        List<Announcement> announcements =
                announcementRepository.findByScheduleStartAtBetweenAndIsPublicTrue(startDateTime, endDateTime);
        for (Announcement announcement : announcements) {
            DayScheduleResponse response =
                    scheduleMap.get(announcement.getScheduleStartAt().toLocalDate());
            if (announcement.getAnnouncementType() == STUDY) {
                response.study().add(StudyScheduleDto.from(announcement));
            } else {
                response.general().add(GeneralScheduleDto.from(announcement));
            }
        }

        // Application Form
        List<Announcement> applicationAnnouncements =
                announcementRepository.findApplicationSchedule(startDate, endDate);
        for (Announcement applicationAnnouncement : applicationAnnouncements) {
            LocalDate applicationStartDate =
                    applicationAnnouncement.getApplicationForm().getDateRange().getStartDate();
            LocalDate applicationEndDate =
                    applicationAnnouncement.getApplicationForm().getDateRange().getEndDate();
            for (LocalDate date = applicationStartDate; !date.isAfter(applicationEndDate); date = date.plusDays(1)) {
                DayScheduleResponse response = scheduleMap.get(date);
                if (applicationAnnouncement.getAnnouncementType() == STUDY) {
                    response.study().add(StudyScheduleDto.from(applicationAnnouncement));
                } else {
                    response.general().add(GeneralScheduleDto.from(applicationAnnouncement));
                }
            }
        }

        return scheduleMap.values().stream()
                .sorted(Comparator.comparing(DayScheduleResponse::date))
                .toList();
    }
}
