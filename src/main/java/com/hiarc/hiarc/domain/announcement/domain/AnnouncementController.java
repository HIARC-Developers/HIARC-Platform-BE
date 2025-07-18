package com.hiarc.hiarc.domain.announcement.domain;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.SuccessStatus;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnnouncementController {

    @Autowired
    private AnnouncementRepository announcementRepository;

    @GetMapping("/announcements")
    public ApiResponse<List<Announcement>> announcements() {
        List<Announcement> announcements = announcementRepository.findAll();

        return ApiResponse.of(SuccessStatus.OK, announcements);
    }
}
