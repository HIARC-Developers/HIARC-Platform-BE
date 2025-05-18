package com.hiarc.Hiting.domain.admin.controller;

import com.hiarc.Hiting.domain.admin.dto.*;
import com.hiarc.Hiting.domain.admin.entity.Date;
import com.hiarc.Hiting.domain.admin.repository.DateRepository;
import com.hiarc.Hiting.domain.admin.service.AdminService;
import com.hiarc.Hiting.domain.admin.service.DateService;
import com.hiarc.Hiting.domain.hiting.dto.HitingDTO;
import com.hiarc.Hiting.domain.hiting.service.HitingService;
import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import com.hiarc.Hiting.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.Hiting.global.common.apiPayload.code.status.SuccessStatus;
import com.hiarc.Hiting.global.common.exception.DuplicateStudentsException;
import com.hiarc.Hiting.global.common.exception.GeneralException;
import com.hiarc.Hiting.global.common.exception.NotFoundException;
import com.hiarc.Hiting.global.common.exception.SolvedAcException;
import com.hiarc.Hiting.global.enums.DefaultDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin")
public class AdminController implements AdminConfiguration {

    private final AdminService adminService;
    private final DateService dateService;
    private final HitingService hitingService;
    private final DateRepository dateRepository;

    // 관리자 페이지 접근 전 권한 검증용 API
    @GetMapping("/auth-check")
    public ResponseEntity<ApiResponse<Void>> authCheck() {
        return ResponseEntity.ok(ApiResponse.onSuccess());
    }

    @PostMapping("/one-student")
    public ResponseEntity<ApiResponse<?>> addOneStudent(@RequestBody StudentRequestDTO request) {
        try {
            adminService.addOneStudent(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.onSuccess());

        } catch (DuplicateStudentsException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.of(ErrorStatus.MEMBER_EXIST, e.getDuplicateHandles()));
        } catch (SolvedAcException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.of(ErrorStatus.OPEN_API_FAIL, null));
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.MEMBER_NOT_FOUND, null));
        }
    }

    @PostMapping("/reset/term")
    public ResponseEntity<ApiResponse<?>> resetTermAndAddStudents(@RequestBody List<StudentRequestDTO> requests) {

        adminService.newTerm();

        try {
            adminService.addStudents(requests);
            hitingService.realTimeHitings();
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.onSuccess());
        } catch (DuplicateStudentsException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.of(ErrorStatus.MEMBER_CONFLICT, e.getDuplicateHandles()));
        } catch (SolvedAcException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.of(ErrorStatus.OPEN_API_FAIL, null));
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.MEMBER_NOT_FOUND, null));
        }
    }

    @PostMapping("/reset/season")
    public ResponseEntity<ApiResponse<Void>> resetSeason() {
        adminService.seasonEndReset();
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.onSuccess());
    }

    @PostMapping("/reset/event")
    public ResponseEntity<ApiResponse<Void>> resetEvent() {
        adminService.eventEndReset();
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.onSuccess());
    }

    @PostMapping("/season/new")
    public ResponseEntity<ApiResponse<Void>> changeSeasonDate(@RequestBody DateDTO request) {
        try {
            dateService.changeSeasonDate(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.onSuccess());
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.DATE_NOT_FOUND, null));
        } catch (GeneralException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.of(ErrorStatus.INVALID_DATE_FORMAT, null));
        }
    }

    @PostMapping("/event/new")
    public ResponseEntity<ApiResponse<Void>> changeEventDate(@RequestBody EventDTO request) {
        try {
            dateService.changeEventAndDate(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.onSuccess());
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.DATE_NOT_FOUND, null));
        } catch (GeneralException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.of(ErrorStatus.INVALID_DATE_FORMAT, null));
        }
    }

    @PostMapping("/season/end")
    public ResponseEntity<ApiResponse<Void>> changeSeasonEndOnly(@RequestBody LocalDateTime end) {
        try {
            dateService.changeSeasonEndOnly(end);
            return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.onSuccess());
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.DATE_NOT_FOUND, null));
        }
    }

    @PostMapping("/event/end")
    public ResponseEntity<ApiResponse<Void>> changeEventEndOnly(@RequestBody LocalDateTime end) {
        try {
            dateService.changeEventEndOnly(end);
            return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.onSuccess());
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.DATE_NOT_FOUND, null));
        }
    }

    @PostMapping("/first-season")
    public ResponseEntity<ApiResponse<Void>> changeFirstSeasonDate() {

        LocalDateTime defaultStart = DefaultDate.DEFAULT_START.getDateTime();
        LocalDateTime defaultEnd = DefaultDate.DEFAULT_START.getDateTime();

        Date date = Date.builder()
                .seasonStart(defaultStart)
                .seasonEnd(defaultEnd)
                .eventStart(defaultStart)
                .eventEnd(defaultEnd)
                .build();
        dateRepository.save(date);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.onSuccess());
    }

    @PutMapping("/new-solved")
    public ResponseEntity<ApiResponse<Void>> changeHiting(@RequestParam String handle, @RequestBody HitingDTO request) {
        try {
            adminService.changeHiting(handle, request);
            return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.of(SuccessStatus.OK, null));
        } catch (NotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.of(ErrorStatus.MEMBER_NOT_FOUND, null));
        }
    }
}
