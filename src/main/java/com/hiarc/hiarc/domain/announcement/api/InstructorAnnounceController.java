package com.hiarc.hiarc.domain.announcement.api;

import com.hiarc.hiarc.domain.announcement.application.InstructorAnnounceService;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 공지 쓰기는 announcement 모듈 소유라 여기에 두고, URL 은 스터디 경로 유지 */
@Tag(name = "스터디 강사", description = "스터디 강사 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/studies/{studyId}/instructor")
public class InstructorAnnounceController {

    private final InstructorAnnounceService instructorAnnounceService;

    @Operation(summary = "공지 생성", description = "Study 타입의 공지를 생성합니다")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/announcements")
    public ResponseEntity<AdminAnnouncementSimpleResponse> createAnnouncement(
            @PathVariable Long studyId, @RequestBody @Valid AnnouncementCreateRequest request) {
        return ResponseEntity.ok(instructorAnnounceService.createAnnouncement(studyId, request));
    }

    @Operation(summary = "공지 수정", description = "Study 타입의 공지를 수정합니다")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PatchMapping("/announcements/{announcementId}")
    public ResponseEntity<AdminAnnouncementSimpleResponse> updateAnnouncement(
            @PathVariable Long studyId,
            @PathVariable Long announcementId,
            @RequestBody @Valid AnnouncementUpdateRequest request) {
        return ResponseEntity.ok(instructorAnnounceService.updateAnnouncement(studyId, announcementId, request));
    }

    @Operation(summary = "공지 삭제", description = "특정 id의 공지를 삭제합니다")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @DeleteMapping("/announcements/{announcementId}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable Long studyId, @PathVariable Long announcementId) {
        instructorAnnounceService.deleteAnnouncement(studyId, announcementId);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "presigned URL 생성",
            description = "이미지 업로드용 S3 presigned URL을 생성합니다." + "contentType은 image/jpeg 또는 content image/png 여야 합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @GetMapping("/image/upload-url")
    public ResponseEntity<PresignedUrlResponse> getPresignedUrl(
            @PathVariable Long studyId, @RequestParam String contentType) {
        return ResponseEntity.ok(instructorAnnounceService.generatePresignedUrl(studyId, contentType));
    }
}
