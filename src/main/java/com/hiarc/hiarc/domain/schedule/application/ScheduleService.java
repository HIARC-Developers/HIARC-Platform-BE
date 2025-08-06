package com.hiarc.hiarc.domain.schedule.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.schedule.dto.request.ScheduleRequestParam;
import com.hiarc.hiarc.domain.schedule.dto.response.DayScheduleResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final AnnouncementRepository announcementRepository;

    public List<DayScheduleResponse> getSchedule(ScheduleRequestParam request) {
        LocalDate median = Optional.ofNullable(request.median()).orElse(LocalDate.now());
        Integer range = request.range();

        Local

        // Todo: Rating 로직

        announcementRepository.findByScheduledAtBetween()
    }
}
