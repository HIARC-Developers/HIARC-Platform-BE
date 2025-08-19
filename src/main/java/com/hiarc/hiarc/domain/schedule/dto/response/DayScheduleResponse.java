package com.hiarc.hiarc.domain.schedule.dto.response;

import com.hiarc.hiarc.domain.schedule.dto.ScheduleDto;
import java.time.LocalDate;
import java.util.List;

public record DayScheduleResponse(LocalDate date, List<ScheduleDto> schedules) {}
