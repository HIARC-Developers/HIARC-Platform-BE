package com.hiarc.hiarc.domain.announcement.api;

import com.hiarc.hiarc.domain.announcement.application.AdminAnnounceService;
import com.hiarc.hiarc.domain.announcement.dto.request.AdminAnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "운영진 공지사항 관리", description = "운영진 공지사항 관리 관련 API")
@RestController
@RequestMapping("/admin/announcements")
@RequiredArgsConstructor
public class AdminAnnouncementController {

    private final AdminAnnounceService adminAnnouncementService;

    @Operation(summary = "공지 목록 조회", description = "공지 목록을 조회합니다. admin용 정보를 담고 있습니다.")
    @GetMapping
    public ResponseEntity<Page<AdminAnnouncementSimpleResponse>> getAllAnnouncements(
            AdminAnnouncementSearchRequest request, Pageable pageable) {
        return ResponseEntity.ok(adminAnnouncementService.searchAnnouncements(request, pageable));
    }

    @Operation(summary = "공지 상세 조회", description = "특정 공지를 조회합니다. admin용 정보를 담고 있습니다.")
    @GetMapping("/{announcementId}")
    public ResponseEntity<AdminAnnouncementDetailResponse> getAnnouncement(
            AdminAnnouncementSearchRequest request, @PathVariable Long announcementId) {
        return ResponseEntity.ok(adminAnnouncementService.getAnnouncement(request, announcementId));
    }

    // Todo: 공지 생성 로직 개편. StudyInstructorService에서 AdminAnnouncementService를 참조하도록. 이하동일
    @Operation(
            summary = "presigned URL 생성",
            description = "이미지 업로드용 S3 presigned URL을 생성합니다." + "contentType은 image/jpeg 또는 content image/png 여야 합니다.")
    @GetMapping("/image/upload-url")
    public ResponseEntity<PresignedUrlResponse> getPresignedUrl(@RequestParam String contentType) {
        return ResponseEntity.ok(adminAnnouncementService.getPresignedUrl(contentType));
    }

    // Todo: 공지 생성 로직 개편.
    @Operation(summary = "공지 생성", description = "공지를 생성합니다")
    @PostMapping
    public ResponseEntity<AdminAnnouncementSimpleResponse> createAnnouncement(
            @RequestBody AnnouncementCreateUpdateRequest request) {
        return ResponseEntity.ok(adminAnnouncementService.createAnnouncement(request));
    }

    // Todo: 공지 수정 로직 개편.
    @Operation(summary = "공지 수정", description = "공지를 수정합니다")
    @PatchMapping("/{announcementId}")
    public ResponseEntity<AdminAnnouncementSimpleResponse> updateAnnouncement(
            @PathVariable Long announcementId, @RequestBody AnnouncementCreateUpdateRequest request) {
        return ResponseEntity.ok(adminAnnouncementService.updateAnnouncement(announcementId, request));
    }

    @Operation(summary = "공지 삭제", description = "특정 id의 공지를 삭제합니다")
    @DeleteMapping("/{announcementId}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable Long announcementId) {
        adminAnnouncementService.deleteAnnouncement(announcementId);
        return ResponseEntity.ok().build();
    }
}
