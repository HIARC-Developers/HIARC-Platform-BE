package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.study.application.StudyService;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateAssignmentRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyNoticeRequest;
import com.hiarc.hiarc.domain.study.dto.response.AssignmentStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.AttendanceCodeResponse;
import com.hiarc.hiarc.domain.study.dto.response.AttendanceStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyMemberDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "스터디 강사", description = "스터디 강사 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/studies/{studyId}/instructor")
public class InstructorStudyController {

    private final StudyService studyService;

    @Operation(summary = "스터디원 모집", description = "스터디원을 모집합니다.")
    @PostMapping("/recruit")
    public ResponseEntity<Void> recruitStudyMembers(@PathVariable Long studyId) {
        studyService.recruitStudyMembers(studyId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 공지 등록", description = "스터디 공지를 등록합니다.")
    @PostMapping("/notice")
    public ResponseEntity<Void> createStudyNotice(
            @PathVariable Long studyId, @RequestBody CreateStudyNoticeRequest request) {
        studyService.createStudyNotice(studyId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디원 목록 조회", description = "스터디원 리스트를 조회합니다.")
    @GetMapping("/members")
    public ResponseEntity<List<StudyMemberDetailResponse>> getStudyMembers(@PathVariable Long studyId) {
        return ResponseEntity.ok(studyService.getStudyMembers(studyId));
    }

    @Operation(summary = "수강생 출석 현황 조회", description = "수강생 출석 현황을 조회합니다.")
    @GetMapping("/attendance")
    public ResponseEntity<List<AttendanceStatusResponse>> getAttendanceStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(studyService.getAttendanceStatus(studyId));
    }

    @Operation(summary = "수강생 출석 체크", description = "수강생 출석을 체크합니다.")
    @PostMapping("/attendance")
    public ResponseEntity<Void> checkAttendance(
            @PathVariable Long studyId, @RequestBody CheckAttendanceRequest request) {
        studyService.checkAttendance(studyId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수강생 과제 현황 조회", description = "수강생 과제 현황을 조회합니다.")
    @GetMapping("/assignment")
    public ResponseEntity<List<AssignmentStatusResponse>> getHomeworkStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(studyService.getAssignmentStatus(studyId));
    }

    @Operation(summary = "스터디 소개 문구 수정", description = "스터디장이 자신의 스터디 소개 문구를 수정합니다.")
    @PatchMapping("/introduction")
    public ResponseEntity<Void> updateStudyIntroduction(
            @PathVariable Long studyId, @RequestBody UpdateIntroductionRequest request) {
        studyService.updateStudyIntroduction(studyId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "주차별 과제 등록/수정", description = "특정 주차의 과제를 등록하거나 수정합니다.")
    @PostMapping("/assignments/{week}")
    public ResponseEntity<Void> createOrUpdateAssignment(
            @PathVariable Long studyId, @PathVariable Integer week, @RequestBody CreateAssignmentRequest request) {
        studyService.createOrUpdateAssignment(studyId, week, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "출결 번호 생성", description = "특정 주차의 출결을 위한 6자리 번호를 생성하여 3분간 유지합니다.")
    @PostMapping("/attendance-code/{week}")
    public ResponseEntity<AttendanceCodeResponse> generateAttendanceCode(
            @PathVariable Long studyId, @PathVariable Integer week) {
        String code = studyService.generateAttendanceCode(studyId, week);
        return ResponseEntity.ok(new AttendanceCodeResponse(code));
    }
}
