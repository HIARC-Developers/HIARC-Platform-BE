package com.hiarc.hiarc.domain.schedule.dto.response;

import com.hiarc.hiarc.domain.schedule.dto.GeneralScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.RatingScheduleDto;
import com.hiarc.hiarc.domain.schedule.dto.StudyScheduleDto;
import java.time.LocalDate;
import java.util.List;

public record DayScheduleResponse(
        LocalDate date,
        List<RatingScheduleDto> rating,
        List<StudyScheduleDto> study,
        List<GeneralScheduleDto> general) {}
