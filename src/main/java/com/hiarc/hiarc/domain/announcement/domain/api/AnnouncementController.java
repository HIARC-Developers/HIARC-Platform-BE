package com.hiarc.hiarc.domain.announcement.domain.api;

import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.domain.PageInfo;
import com.hiarc.hiarc.domain.announcement.domain.application.AnnouncementService;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementListResponse;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementSearchResponse;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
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

    @GetMapping("/announcements/{id}")
    public ResponseEntity<AnnouncementDetailResponse> getAnnouncement(@PathVariable Long id) throws NotFoundException {
        return ResponseEntity.ok(announcementService.getAnnouncement(id));
    }
}
