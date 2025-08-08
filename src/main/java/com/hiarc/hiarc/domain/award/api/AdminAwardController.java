package com.hiarc.hiarc.domain.award.api;

import com.hiarc.hiarc.domain.award.application.AdminAwardService;
import com.hiarc.hiarc.domain.award.dto.request.AdminAwardCreateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Award", description = "Admin Award related APIs")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/awards")
public class AdminAwardController {

    private final AdminAwardService adminAwardService;

    @Operation(summary = "Create Awards", description = "수상을 생성합니다.")
    @PostMapping
    public ResponseEntity<Void> createOfficialAward(@RequestBody AdminAwardCreateRequest request) {
        adminAwardService.createOfficialAward(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Update Award", description = "수상을 수정합니다.")
    @PatchMapping("/{awardId}")
    public ResponseEntity<Void> updateAward(@PathVariable Long awardId, @RequestBody AwardCreateUpdateRequest request) {
        adminAwardService.updateAward(awardId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Delete Award", description = "수상을 삭제합니다.")
    @DeleteMapping("/{awardId}")
    public ResponseEntity<Void> deleteAward(@PathVariable Long awardId) {
        adminAwardService.deleteAward(awardId);
        return ResponseEntity.ok().build();
    }
}
