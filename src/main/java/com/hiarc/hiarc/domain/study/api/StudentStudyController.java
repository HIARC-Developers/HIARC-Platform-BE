package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.study.application.StudentStudyService;
import com.hiarc.hiarc.domain.study.dto.request.RoundAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.response.CurrentStudyForAttendanceResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyStudyDetailResponse;
import com.hiarc.hiarc.domain.study.dto.response.RoundAssignmentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "스터디 수강생", description = "스터디 수강생 관련 API")
@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class StudentStudyController {

    private final StudentStudyService studentStudyService;

    // ASSOCIATE
    @Operation(summary = "내 스터디 상세 정보 조회", description = "특정 스터디에서 내가 참여한 정보를 상세하게 조회합니다. 회차 순으로 정렬되어 제공됩니다.")
    @PreAuthorize("hasAnyRole('ASSOCIATE', 'REGULAR', 'ADMIN')")
    @GetMapping("/{studyId}/me")
    public ResponseEntity<MyStudyDetailResponse> getMyStudyDetail(@PathVariable Long studyId) {
        return ResponseEntity.ok(studentStudyService.getMyStudyDetail(studyId));
    }

    // ASSOCIATE
    @Operation(summary = "라운드별 과제 열람", description = "특정 스터디의 특정 과제를 열람합니다.")
    @PreAuthorize("hasAnyRole('ASSOCIATE', 'REGULAR', 'ADMIN')")
    @GetMapping("/{studyId}/lecture/{round}/assignment")
    public ResponseEntity<RoundAssignmentResponse> getRoundAssignment(
            @PathVariable Long studyId, @PathVariable Integer round) {
        return ResponseEntity.ok(studentStudyService.getRoundAssignment(studyId, round));
    }

    // REGULAR
    @Operation(summary = "라운드별 출석 체크", description = "특정 스터디의 특정 라운드에 출석합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/{studyId}/lecture/{round}/attendance-code")
    public ResponseEntity<Void> attendRound(
            @PathVariable Long studyId, @PathVariable Integer round, @RequestBody RoundAttendanceRequest request) {
        studentStudyService.attendRound(studyId, round, request);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "현재 출석 가능한 강의 조회", description = "현재 시간 기준, 수강생이 출석해야 할 강의 정보를 조회합니다. 이미 출결을 완료했다면 예외를 반환합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @GetMapping("/me/current-for-attendance")
    public ResponseEntity<CurrentStudyForAttendanceResponse> findCurrentLectureForAttendance() {
        return ResponseEntity.ok(studentStudyService.findCurrentLectureForAttendance());
    }

    // ASSOCIATE
    @Operation(
            summary = "스터디 강의 공지 조회",
            description = "스터디의 강의 공지를 조회합니다. 강사 또는 관리자라면, 비공개 강의도 조회 가능하며, 비공개 강의도 이웃 page 정보에 포함됩니다.")
    @PreAuthorize("hasAnyRole('ASSOCIATE', 'REGULAR', 'ADMIN')")
    @PostMapping("/{studyId}/{round}")
    public ResponseEntity<AnnouncementDetailResponse> getLectureDetail(
            @PathVariable Long studyId, @PathVariable Integer round) {
        return ResponseEntity.ok(studentStudyService.getLectureDetail(studyId, round));
    }
}
