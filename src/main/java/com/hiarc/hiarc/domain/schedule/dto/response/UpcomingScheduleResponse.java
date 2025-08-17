package com.hiarc.hiarc.domain.schedule.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.schedule.dto.RatingScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.ScheduleDto;
import java.util.List;
import java.util.stream.Stream;

public record UpcomingScheduleResponse(RatingScheduleDto rating, List<ScheduleDto> schedules) {
    public static UpcomingScheduleResponse of(
            RatingScheduleDto rating, List<Announcement> futureSchedules, List<Announcement> pastSchedules) {
        return new UpcomingScheduleResponse(
                rating,
                Stream.concat(futureSchedules.stream(), pastSchedules.stream())
                        .map(ScheduleDto::from)
                        .toList());
    }
}
