package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.study.application.InstructorStudyService;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateAssignmentRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyNoticeRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudentStatusRequest;
import com.hiarc.hiarc.domain.study.dto.response.*;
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

    private final InstructorStudyService instructorStudyService;

    @Operation(summary = "스터디원 모집", description = "스터디원을 모집합니다.")
    @PostMapping("/recruit")
    public ResponseEntity<Void> recruitStudyMembers(@PathVariable Long studyId) {
        instructorStudyService.recruitStudyMembers(studyId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 공지 등록", description = "스터디 공지를 등록합니다.")
    @PostMapping("/notice")
    public ResponseEntity<Void> createStudyNotice(
            @PathVariable Long studyId, @RequestBody CreateStudyNoticeRequest request) {
        instructorStudyService.createStudyNotice(studyId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "공지 생성", description = "Lecture 또는 Study 타입의 공지를 생성합니다")
    @PostMapping("/announcements")
    public ResponseEntity<AdminAnnouncementSimpleResponse> createAnnouncement(
            @PathVariable Long studyId, @RequestBody AnnouncementCreateUpdateRequest request) {
        return ResponseEntity.ok(instructorStudyService.createAnnouncement(studyId, request));
    }

    @Operation(summary = "공지 수정", description = "Lecture 또는 Study 타입의 공지를 수정합니다")
    @PatchMapping("/announcements/{announcementId}")
    public ResponseEntity<AdminAnnouncementSimpleResponse> updateAnnouncement(
            @PathVariable Long studyId,
            @PathVariable Long announcementId,
            @RequestBody AnnouncementCreateUpdateRequest request) {
        return ResponseEntity.ok(instructorStudyService.updateAnnouncement(studyId, announcementId, request));
    }

    @Operation(summary = "공지 삭제", description = "특정 id의 공지를 삭제합니다")
    @DeleteMapping("/announcements/{announcementId}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable Long studyId, @PathVariable Long announcementId) {
        instructorStudyService.deleteAnnouncement(studyId, announcementId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수강생 출결/과제 현황 목록 조회", description = "모든 수강생의 출결 및 과제 현황을 함께 조회합니다.")
    @GetMapping("/status")
    public ResponseEntity<List<StudentStatusSimpleResponse>> getStudentsStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(instructorStudyService.getStudentsStatus(studyId));
    }

    @Operation(summary = "수강생 개별 출결/과제 현황 조회", description = "특정 수강생의 출결 및 과제 현황을 함께 조회합니다.")
    @GetMapping("/status/{memberId}")
    public ResponseEntity<StudentStatusDetailResponse> getStudentStatus(
            @PathVariable Long studyId, @PathVariable Long memberId) {
        return ResponseEntity.ok(instructorStudyService.getStudentStatus(studyId, memberId));
    }

    @Operation(summary = "수강생 출석 체크", description = "수강생 출석을 체크합니다.")
    @PostMapping("/attendance")
    public ResponseEntity<Void> checkAttendance(
            @PathVariable Long studyId, @RequestBody CheckAttendanceRequest request) {
        instructorStudyService.checkAttendance(studyId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수강생 출결/과제 현황 수정", description = "특정 수강생의 출결 및 과제 현황을 수정합니다.")
    @PatchMapping("/status/{memberId}")
    public ResponseEntity<Void> updateStudentStatus(
            @PathVariable Long studyId, @PathVariable Long memberId, @RequestBody UpdateStudentStatusRequest request) {
        instructorStudyService.updateStudentStatus(studyId, memberId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 소개 문구 수정", description = "스터디장이 자신의 스터디 소개 문구를 수정합니다.")
    @PatchMapping("/introduction")
    public ResponseEntity<Void> updateStudyIntroduction(
            @PathVariable Long studyId, @RequestBody UpdateIntroductionRequest request) {
        instructorStudyService.updateStudyIntroduction(studyId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "라운드별 과제 등록/수정", description = "특정 라운드의 과제를 등록하거나 수정합니다.")
    @PostMapping("/assignments/{round}")
    public ResponseEntity<Void> createOrUpdateAssignment(
            @PathVariable Long studyId, @PathVariable Integer round, @RequestBody CreateAssignmentRequest request) {
        instructorStudyService.createOrUpdateAssignment(studyId, round, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "출결 번호 생성", description = "특정 라운드의 출결을 위한 6자리 번호를 생성하여 10분간 유지합니다.")
    @PostMapping("/attendance-code/{round}")
    public ResponseEntity<AttendanceCodeResponse> generateAttendanceCode(
            @PathVariable Long studyId, @PathVariable Integer round) {
        String code = instructorStudyService.generateAttendanceCode(studyId, round);
        return ResponseEntity.ok(new AttendanceCodeResponse(code));
    }

    @Operation(
            summary = "presigned URL 생성",
            description = "이미지 업로드용 S3 presigned URL을 생성합니다." + "contentType은 image/jpeg 또는 content image/png 여야 합니다.")
    @GetMapping("/image/upload-url")
    public ResponseEntity<PresignedUrlResponse> getPresignedUrl(
            @PathVariable Long studyId, @RequestParam String contentType) {
        return ResponseEntity.ok(instructorStudyService.generatePresignedUrl(studyId, contentType));
    }

    @Operation(summary = "학생 탈퇴", description = "스터디에서 특정 학생을 탈퇴시킵니다.")
    @DeleteMapping("/students/{memberId}")
    public ResponseEntity<Void> withdrawStudent(@PathVariable Long studyId, @PathVariable Long memberId) {
        instructorStudyService.withdrawStudent(studyId, memberId);
        return ResponseEntity.ok().build();
    }
}
