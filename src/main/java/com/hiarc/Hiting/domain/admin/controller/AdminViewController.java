package com.hiarc.Hiting.domain.admin.controller;

import com.hiarc.Hiting.domain.admin.dto.*;
import com.hiarc.Hiting.domain.admin.entity.Date;
import com.hiarc.Hiting.domain.admin.entity.RecentEvent;
import com.hiarc.Hiting.domain.admin.repository.DateRepository;
import com.hiarc.Hiting.domain.admin.service.AdminService;
import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import com.hiarc.Hiting.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.Hiting.global.common.apiPayload.code.status.SuccessStatus;
import com.hiarc.Hiting.global.common.exception.NotFoundException;
import com.hiarc.Hiting.global.enums.EventCategory;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/rlaehdghks8383")
public class AdminViewController implements AdminViewConfiguration{

    private final AdminService adminService;
    private final DateRepository dateRepository;

    @GetMapping("/recent-season")
    public ResponseEntity<ApiResponse<WrapRecentSeasonDTO>> checkRecentSeason() {
        WrapRecentSeasonDTO response = adminService.wrapRecentSeason();
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
    }

    @GetMapping("/recent-event")
    public ResponseEntity<ApiResponse<WrapRecentEventDTO>> checkRecentEvent() {
        WrapRecentEventDTO response = adminService.wrapRecentEvent();
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
    }

    @GetMapping("/date")
    public ResponseEntity<ApiResponse<DateViewDTO>> checkDate() {
        Date date = dateRepository.findTopByOrderByIdAsc()
                .orElseThrow(() -> new NotFoundException(ErrorStatus.DATE_NOT_FOUND));

        DateDTO season = new DateDTO(
                date.getSeasonStart(),
                date.getSeasonEnd()
        );

        EventDTO event = new EventDTO(
                date.getEventStart(),
                date.getEventEnd(),
                date.getEventCategory().toString(),
                date.getDetailCategory()
        );

        DateViewDTO response = new DateViewDTO(season, event);
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
    }




}

