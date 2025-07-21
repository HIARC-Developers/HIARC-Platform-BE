package com.hiarc.hiarc.domain.announcement.domain;

import com.hiarc.hiarc.domain.announcement.domain.dto.*;
import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.SuccessStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

@RestController
public class AnnouncementController {

    @Autowired
    private AnnouncementService announcementService;

    @GetMapping("/announcements")
    public ApiResponse<AnnouncementSearchResponse> searchAnnouncements(
            @PageableDefault(page = 0, size = 10) Pageable pageable,
            @RequestParam(required = false) AnnouncementType announcementType,
            @RequestParam(required = false) String query) {

        Page<AnnouncementListResponse> resultPage =
                announcementService.searchAnnouncements(pageable, announcementType, query);

        AnnouncementSearchResponse response =
                new AnnouncementSearchResponse(resultPage.getContent(), new PageInfo(resultPage));

        return ApiResponse.of(SuccessStatus.OK, response);
    }

    @GetMapping("/announcements/{id}")
    public ApiResponse<AnnouncementDetailResponse> getAnnouncement(@PathVariable Long id) throws NotFoundException {
        return ApiResponse.of(SuccessStatus.OK, announcementService.getAnnouncement(id));
    }

    @PostMapping("/admin/announcements")
    public ApiResponse<AnnouncementDetailResponse> createAnnouncement(@RequestBody AnnouncementRequest request) {
        return ApiResponse.of(SuccessStatus.OK, announcementService.createAnnouncement(request));
    }

    @PatchMapping("/admin/announcements/{id}")
    public ApiResponse<AnnouncementDetailResponse> updateAnnouncement(
            @PathVariable Long id, @RequestBody AnnouncementUpdateRequest requestDto) { // 수정할 내용을 담은 DTO
        return ApiResponse.of(SuccessStatus.OK, announcementService.updateAnnouncement(id, requestDto));
    }

    @DeleteMapping("/admin/announcements/{id}")
    public ApiResponse<Void> deleteAnnouncement(@PathVariable Long id) {
        announcementService.deleteAnnouncement(id);
        return ApiResponse.onSuccess();
    }
}
