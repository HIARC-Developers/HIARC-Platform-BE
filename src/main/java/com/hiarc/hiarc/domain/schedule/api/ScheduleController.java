package com.hiarc.hiarc.domain.schedule.api;

import com.hiarc.hiarc.domain.schedule.application.ScheduleService;
import com.hiarc.hiarc.domain.schedule.dto.request.ScheduleRequestParam;
import com.hiarc.hiarc.domain.schedule.dto.response.DayScheduleResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Schedule", description = "Schedule related APIs")
@RestController
@RequestMapping("/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    @Operation(summary = "Get Schedule by base date", description = "기준일을 통해 스케줄을 조회합니다.")
    @GetMapping
    public ResponseEntity<List<DayScheduleResponse>> getSchedule(@Valid ScheduleRequestParam request) {
        return ResponseEntity.ok(scheduleService.getSchedule(request));
    }
}
