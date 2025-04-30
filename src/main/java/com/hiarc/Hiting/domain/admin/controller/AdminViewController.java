package com.hiarc.Hiting.domain.admin.controller;

import com.hiarc.Hiting.domain.admin.dto.*;
import com.hiarc.Hiting.domain.admin.entity.Students;
import com.hiarc.Hiting.domain.admin.repository.DateRepository;
import com.hiarc.Hiting.domain.admin.service.AdminViewService;
import com.hiarc.Hiting.domain.admin.dto.LevelSolvedDTO;
import com.hiarc.Hiting.domain.hiting.dto.HitingDTO;
import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import com.hiarc.Hiting.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.Hiting.global.common.apiPayload.code.status.SuccessStatus;
import com.hiarc.Hiting.global.common.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/rlaehdghks8383")
public class AdminViewController implements AdminViewConfiguration{

    private final AdminViewService adminViewService;


    @GetMapping("/recent-season")
    public ResponseEntity<ApiResponse<WrapRecentSeasonDTO>> checkRecentSeason() {
        WrapRecentSeasonDTO response = adminViewService.wrapRecentSeason();
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
    }

    @GetMapping("/recent-event")
    public ResponseEntity<ApiResponse<WrapRecentEventDTO>> checkRecentEvent() {
        WrapRecentEventDTO response = adminViewService.wrapRecentEvent();
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
    }

    @GetMapping("/date")
    public ResponseEntity<ApiResponse<DateViewDTO>> checkDate() {
        DateViewDTO response = adminViewService.getDate();
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
    }

    @GetMapping("/solved-level")
    public ResponseEntity<ApiResponse<List<LevelSolvedDTO>>> checkLevelSolved(@RequestParam String handle) {
       try {
           List<LevelSolvedDTO> response = adminViewService.getLevelSolved(handle);
           return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
       } catch (NotFoundException e) {
           return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.MEMBER_NOT_FOUND, null));
       }
    }

    @GetMapping("/hiting")
    public ResponseEntity<ApiResponse<HitingDTO>> checkEachHiting(@RequestParam String handle) {
        try {
            HitingDTO response = adminViewService.getEachHiting(handle);
            return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, response));
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.MEMBER_NOT_FOUND, null));

        }
    }

}

