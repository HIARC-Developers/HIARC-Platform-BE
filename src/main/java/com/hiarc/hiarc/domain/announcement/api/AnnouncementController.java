package com.hiarc.hiarc.domain.announcement.api;

import com.hiarc.hiarc.domain.announcement.application.AnnouncementService;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "공지사항", description = "공지사항 관련 API")
@RestController
@RequestMapping("/announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    // 공개
    @Operation(summary = "공지 페이지 검색", description = "공지를 쿼리 및 페이징하여 검색합니다.")
    @GetMapping
    public ResponseEntity<Page<AnnouncementSimpleResponse>> searchAnnouncements(
            AnnouncementSearchRequest request, Pageable pageable) {
        return ResponseEntity.ok(announcementService.searchAnnouncements(request, pageable));
    }

    // 공개
    @Operation(summary = "특정 공지 조회", description = "특정 id의 공지를 조회합니다.")
    @GetMapping("/{announcementId}")
    public ResponseEntity<AnnouncementDetailResponse> getAnnouncement(
            AnnouncementSearchRequest request, @PathVariable Long announcementId) {
        return ResponseEntity.ok(announcementService.getAnnouncement(request, announcementId));
    }
}
