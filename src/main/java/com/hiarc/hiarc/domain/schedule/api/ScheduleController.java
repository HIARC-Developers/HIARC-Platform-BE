package com.hiarc.hiarc.domain.schedule.api;

import com.hiarc.hiarc.domain.schedule.application.ScheduleService;
import com.hiarc.hiarc.domain.schedule.dto.request.ScheduleRequestParam;
import com.hiarc.hiarc.domain.schedule.dto.response.DayScheduleResponse;
import com.hiarc.hiarc.domain.schedule.dto.response.ExternalScheduleResponse;
import com.hiarc.hiarc.domain.schedule.dto.response.UpcomingScheduleResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "스케줄", description = "스케줄 관련 API")
@RestController
@RequestMapping("/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    // 공개
    @Operation(summary = "스케줄 캘린더 조회", description = "기준일을 통해 스케줄을 조회합니다.")
    @GetMapping("/calendar")
    public ResponseEntity<List<DayScheduleResponse>> getSchedule(@Valid ScheduleRequestParam request) {
        return ResponseEntity.ok(scheduleService.getSchedule(request));
    }

    // 공개
    @Operation(
            summary = "스케줄 다가오는 소식 조회",
            description = "현재를 기준으로 외부 카테고리를 제외한 전후 스케줄 최대 20개를 조회합니다. 하이팅 정보도 함께 전달됩니다.")
    @GetMapping("/upcoming")
    public ResponseEntity<UpcomingScheduleResponse> getUpcomingSchedule() {
        return ResponseEntity.ok(scheduleService.getUpcomingSchedule());
    }

    // 공개
    @Operation(summary = "스케줄 외부 소식 조회", description = "현재를 기준으로 외부 카테고리의 전후 스케줄 최대 20개를 조회합니다.")
    @GetMapping("/external")
    public ResponseEntity<ExternalScheduleResponse> getExternalSchedule() {
        return ResponseEntity.ok(scheduleService.getExternalSchedule());
    }
}
