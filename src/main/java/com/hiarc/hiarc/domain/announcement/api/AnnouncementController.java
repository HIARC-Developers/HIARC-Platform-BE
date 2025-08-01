package com.hiarc.hiarc.domain.announcement.api;

import com.hiarc.hiarc.domain.announcement.application.AnnouncementService;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.domain.PageInfo;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementListResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    @Operation(summary = "공지 페이지 검색", description = "공지를 페이징하여 검색합니다.")
    @GetMapping("/announcements")
    public ResponseEntity<AnnouncementSearchResponse> searchAnnouncements(
            @PageableDefault(page = 0, size = 10) Pageable pageable,
            @RequestParam(required = false) AnnouncementType announcementType,
            @RequestParam(required = false) String query) {

        Page<AnnouncementListResponse> resultPage =
                announcementService.searchAnnouncements(pageable, announcementType, query);

        AnnouncementSearchResponse response =
                new AnnouncementSearchResponse(resultPage.getContent(), new PageInfo(resultPage));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "특정 공지 조회", description = "특정 id의 공지를 조회합니다.")
    @GetMapping("/announcements/{id}")
    public ResponseEntity<AnnouncementDetailResponse> getAnnouncement(@PathVariable Long id) {
        return ResponseEntity.ok(announcementService.getAnnouncement(id));
    }
}
