package com.hiarc.hiarc.domain.schedule.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.schedule.dto.ScheduleDto;
import java.util.List;
import java.util.stream.Stream;

public record ExternalScheduleResponse(List<ScheduleDto> schedules) {
    public static ExternalScheduleResponse of(List<Announcement> futureSchedules, List<Announcement> pastSchedules) {
        return new ExternalScheduleResponse(Stream.concat(futureSchedules.stream(), pastSchedules.stream())
                .map(ScheduleDto::from)
                .toList());
    }
}
