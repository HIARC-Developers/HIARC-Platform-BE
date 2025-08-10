package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.StudentStudyService;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceCodeRequest;
import com.hiarc.hiarc.domain.study.dto.response.CurrentStudyForAttendanceResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyAssignmentStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyAttendanceStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyStudyDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class StudentStudyController {

    private final StudentStudyService studentStudyService;

    @GetMapping("/{studyId}/me") // ✨ 상세 정보는 여기서 한 번에 조회
    public ResponseEntity<MyStudyDetailResponse> getMyStudyDetail(@PathVariable Long studyId) {
        return ResponseEntity.ok(studentStudyService.getMyStudyDetail(studyId));
    }

    @GetMapping("/{studyId}/attendance")
    public ResponseEntity<MyAttendanceStatusResponse> getMyAttendanceStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(studentStudyService.getMyAttendanceStatus(studyId));
    }

    @GetMapping("/{studyId}/assignment")
    public ResponseEntity<MyAssignmentStatusResponse> getMyAssignmentStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(studentStudyService.getMyAssignmentStatus(studyId));
    }

    @PostMapping("/{studyId}/{round}/attendance")
    public ResponseEntity<Void> attendRound(@PathVariable Long studyId, @PathVariable Integer round) {
        studentStudyService.attendRound(studyId, round);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "현재 출석 가능한 스터디 조회", description = "현재 시간 기준, 수강생이 출석해야 할 스터디 정보를 조회합니다.")
    @GetMapping("/me/current-for-attendance")
    public ResponseEntity<CurrentStudyForAttendanceResponse> findCurrentStudyForAttendance() {
        return ResponseEntity.ok(studentStudyService.findCurrentStudyForAttendance());
    }

    @Operation(summary = "출결 번호로 출석 체크", description = "발급된 출결 번호를 제출하여 출석을 완료합니다.")
    @PostMapping("/attendance/check-code")
    public ResponseEntity<Void> checkAttendanceWithCode(@RequestBody CheckAttendanceCodeRequest request) {
        studentStudyService.checkAttendanceWithCode(request);
        return ResponseEntity.ok().build();
    }
}
