package com.hiarc.hiarc.domain.award.api;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.award.application.AdminAwardService;
import com.hiarc.hiarc.domain.award.application.AwardService;
import com.hiarc.hiarc.domain.award.dto.request.AdminAwardCreateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin 수상 관리", description = "운영진 수상 관리 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/awards")
public class AdminAwardController {

    private final AwardService awardService;
    private final AdminAwardService adminAwardService;

    @Operation(summary = "핸들명 검증", description = "조회한 멤버가 서비스 회원이 아니라면 예외가 발생합니다.")
    @PostMapping("/validate-handle")
    public ResponseEntity<Void> validateHandle(@RequestBody @Valid HandleValidationRequest request) {
        adminAwardService.validateHandle(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수상 생성", description = "수상을 생성합니다.")
    @PostMapping
    public ResponseEntity<Void> createOfficialAward(@RequestBody @Valid AdminAwardCreateRequest request) {
        adminAwardService.createOfficialAward(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수상 수정", description = "수상을 수정합니다.")
    @PatchMapping("/{awardId}")
    public ResponseEntity<Void> updateAward(
            @PathVariable Long awardId, @RequestBody @Valid AwardCreateUpdateRequest request) {
        adminAwardService.updateAward(awardId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수상 삭제", description = "수상을 삭제합니다.")
    @DeleteMapping("/{awardId}")
    public ResponseEntity<Void> deleteAward(@PathVariable Long awardId) {
        adminAwardService.deleteAward(awardId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수상 검색", description = "수상을 검색합니다.")
    @GetMapping
    public ResponseEntity<Page<AwardResponse>> searchAwards(AwardSearchRequest request, Pageable pageable) {
        return ResponseEntity.ok(awardService.searchAwards(request, pageable));
    }
}
