package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.StudyService;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyNoticeRequest;
import com.hiarc.hiarc.domain.study.dto.response.AttendanceStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.HomeworkStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyMemberListResponse;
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

    import com.hiarc.hiarc.domain.study.dto.response.StudyMemberDetailResponse;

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
    @GetMapping("/homework")
    public ResponseEntity<List<HomeworkStatusResponse>> getHomeworkStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(studyService.getHomeworkStatus(studyId));
    }
}
