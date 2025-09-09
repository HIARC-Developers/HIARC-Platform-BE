package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.study.application.InstructorStudyService;
import com.hiarc.hiarc.domain.study.dto.request.*;
import com.hiarc.hiarc.domain.study.dto.response.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "스터디 강사", description = "스터디 강사 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/studies/{studyId}/instructor")
public class InstructorStudyController {

    private final InstructorStudyService instructorStudyService;

    // REGULAR
    @Operation(summary = "공지 생성", description = "Study 타입의 공지를 생성합니다")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/announcements")
    public ResponseEntity<AdminAnnouncementSimpleResponse> createAnnouncement(
            @PathVariable Long studyId, @RequestBody @Valid AnnouncementCreateRequest request) {
        return ResponseEntity.ok(instructorStudyService.createAnnouncement(studyId, request));
    }

    // REGULAR
    @Operation(summary = "공지 수정", description = "Study 타입의 공지를 수정합니다")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PatchMapping("/announcements/{announcementId}")
    public ResponseEntity<AdminAnnouncementSimpleResponse> updateAnnouncement(
            @PathVariable Long studyId,
            @PathVariable Long announcementId,
            @RequestBody @Valid AnnouncementUpdateRequest request) {
        return ResponseEntity.ok(instructorStudyService.updateAnnouncement(studyId, announcementId, request));
    }

    // REGULAR
    @Operation(summary = "공지 삭제", description = "특정 id의 공지를 삭제합니다")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @DeleteMapping("/announcements/{announcementId}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable Long studyId, @PathVariable Long announcementId) {
        instructorStudyService.deleteAnnouncement(studyId, announcementId);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "수강생 출결/과제 현황 목록 조회", description = "모든 수강생의 출결 및 과제 현황을 함께 조회합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @GetMapping("/status")
    public ResponseEntity<StudentStatusResponse> getStudentsStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(instructorStudyService.getStudentsStatus(studyId));
    }

    // REGULAR
    @Operation(summary = "수강생 개별 출결/과제 현황 조회", description = "특정 수강생의 출결 및 과제 현황을 함께 조회합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @GetMapping("/status/{memberId}")
    public ResponseEntity<StudentStatusDetailResponse> getStudentStatus(
            @PathVariable Long studyId, @PathVariable Long memberId) {
        return ResponseEntity.ok(instructorStudyService.getStudentStatus(studyId, memberId));
    }

    // REGULAR
    @Operation(summary = "수강생 출결/과제 현황 수정", description = "특정 수강생의 출결 및 과제 현황을 수정합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PatchMapping("/status/{memberId}")
    public ResponseEntity<Void> updateStudentStatus(
            @PathVariable Long studyId, @PathVariable Long memberId, @RequestBody UpdateStudentStatusRequest request) {
        instructorStudyService.updateStudentStatus(studyId, memberId, request);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "스터디 소개 문구 수정", description = "스터디장이 자신의 스터디 소개 문구를 수정합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PatchMapping("/introduction")
    public ResponseEntity<Void> updateStudyIntroduction(
            @PathVariable Long studyId, @RequestBody UpdateIntroductionRequest request) {
        instructorStudyService.updateStudyIntroduction(studyId, request);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "라운드별 과제 등록/수정", description = "특정 라운드의 과제를 등록하거나 수정합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/lecture/{round}/assignment")
    public ResponseEntity<Void> createOrUpdateAssignment(
            @PathVariable Long studyId,
            @PathVariable Integer round,
            @RequestBody @Valid CreateAssignmentRequest request) {
        instructorStudyService.createOrUpdateAssignment(studyId, round, request);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(
            summary = "라운드별 과제 수행 여부 갱신하기",
            description = "스터디 수강생들의 특정 라운드 과제 수행 여부를 백준 스크래핑을 통해 갱신합니다. 비동기 작업이며, 갱신이 완료되기까지 최대 1분 걸릴 수 있습니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PatchMapping("/lecture/{round}/assignment/status")
    public ResponseEntity<Void> checkBojAssignmentStatus(@PathVariable Long studyId, @PathVariable Integer round) {
        instructorStudyService.checkBojAssignmentStatus(studyId, round);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "출결 번호 생성", description = "특정 라운드의 출결을 위한 6자리 번호를 생성하여 10분간 유지합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/lecture/{round}/attendance")
    public ResponseEntity<Void> generateAttendanceCode(
            @PathVariable Long studyId, @PathVariable Integer round, @RequestBody RoundAttendanceRequest request) {
        instructorStudyService.generateAttendanceCode(studyId, round, request);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "출결 번호 열람", description = "특정 라운드의 출결번호를 열람합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @GetMapping("/lecture/{round}/attendance")
    public ResponseEntity<AttendanceCodeResponse> generateAttendanceCode(
            @PathVariable Long studyId, @PathVariable Integer round) {
        return ResponseEntity.ok(instructorStudyService.getAttendanceCode(studyId, round));
    }

    // REGULAR
    @Operation(
            summary = "presigned URL 생성",
            description = "이미지 업로드용 S3 presigned URL을 생성합니다." + "contentType은 image/jpeg 또는 content image/png 여야 합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @GetMapping("/image/upload-url")
    public ResponseEntity<PresignedUrlResponse> getPresignedUrl(
            @PathVariable Long studyId, @RequestParam String contentType) {
        return ResponseEntity.ok(instructorStudyService.generatePresignedUrl(studyId, contentType));
    }

    // REGULAR
    @Operation(summary = "학생 탈퇴", description = "스터디에서 특정 학생을 탈퇴시킵니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @DeleteMapping("/students/{memberId}")
    public ResponseEntity<Void> withdrawStudent(@PathVariable Long studyId, @PathVariable Long memberId) {
        instructorStudyService.withdrawStudent(studyId, memberId);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "스터디 조 추가", description = "스터디 조를 추가합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/group")
    public ResponseEntity<Void> createStudyGroup(
            @PathVariable Long studyId, @RequestBody @Valid StudyGroupCreateRequest request) {
        instructorStudyService.createStudyGroup(studyId, request);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "스터디 조 수정", description = "스터디 조를 수정합니다. 조원이 변경된다면, 변경 이후 조원 정보를 전부 넘겨야 합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PatchMapping("/group/{groupId}")
    public ResponseEntity<Void> updateStudyGroup(
            @PathVariable Long studyId, @PathVariable Long groupId, @RequestBody StudyGroupUpdateRequest request) {
        instructorStudyService.updateStudyGroup(studyId, groupId, request);
        return ResponseEntity.ok().build();
    }

    // REGULAR
    @Operation(summary = "수강생 핸들명 검증", description = "조회한 멤버가 해당 스터디 수강생이 아니라면, 또는 이미 스터디 조에 속해있다면 예외가 발생합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/group/validate-student")
    public ResponseEntity<Void> validateStudent(
            @PathVariable Long studyId, @RequestBody BojHandleValidationRequest request) {
        instructorStudyService.validateStudentHandle(studyId, request);
        return ResponseEntity.ok().build();
    }
}
