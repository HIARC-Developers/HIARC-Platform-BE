package com.hiarc.hiarc.domain.announcement.domain.api;

import com.hiarc.hiarc.domain.announcement.domain.application.AnnouncementService;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/announcements")
@RequiredArgsConstructor
public class AdminAnnouncementController {

    private final AnnouncementService announcementService;

    @Operation(summary = "공지 생성", description = "공지를 생성합니다")
    @PostMapping
    public ResponseEntity<AnnouncementDetailResponse> createAnnouncement(@RequestBody AnnouncementRequest request) {
        return ResponseEntity.ok(announcementService.createAnnouncement(request));
    }

    @Operation(summary = "공지 수정", description = "공지를 수정합니다")
    @PatchMapping("/{id}")
    public ResponseEntity<AnnouncementDetailResponse> updateAnnouncement(
            @PathVariable Long id, @RequestBody AnnouncementUpdateRequest requestDto) { // 수정할 내용을 담은 DTO
        return ResponseEntity.ok(announcementService.updateAnnouncement(id, requestDto));
    }

    @Operation(summary = "특정 공지 수정", description = "특정 id의 공지를 수정합니다")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable Long id) {
        announcementService.deleteAnnouncement(id);
        return ResponseEntity.ok().build();
    }
}
