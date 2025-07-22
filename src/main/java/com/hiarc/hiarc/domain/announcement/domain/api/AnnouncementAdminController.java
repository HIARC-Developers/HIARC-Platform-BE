package com.hiarc.hiarc.domain.announcement.domain.api;

import com.hiarc.hiarc.domain.announcement.domain.application.AnnouncementService;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementDetailResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class AnnouncementAdminController {

    @Autowired
    private AnnouncementService announcementService;

    @PostMapping("/admin/announcements")
    public ResponseEntity<AnnouncementDetailResponse> createAnnouncement(@RequestBody AnnouncementRequest request) {
        return ResponseEntity.ok(announcementService.createAnnouncement(request));
    }

    @PatchMapping("/admin/announcements/{id}")
    public ResponseEntity<AnnouncementDetailResponse> updateAnnouncement(
            @PathVariable Long id, @RequestBody AnnouncementUpdateRequest requestDto) { // 수정할 내용을 담은 DTO
        return ResponseEntity.ok(announcementService.updateAnnouncement(id, requestDto));
    }

    @DeleteMapping("/admin/announcements/{id}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable Long id) {
        announcementService.deleteAnnouncement(id);
        return ResponseEntity.noContent().build();
    }
}
