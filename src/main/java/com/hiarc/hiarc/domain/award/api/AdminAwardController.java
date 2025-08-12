package com.hiarc.hiarc.domain.award.api;

import com.hiarc.hiarc.domain.award.application.AdminAwardService;
import com.hiarc.hiarc.domain.award.dto.request.AdminAwardCreateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "운영진 수상 관리", description = "운영진 수상 관리 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/awards")
public class AdminAwardController {

    private final AdminAwardService adminAwardService;

    @Operation(summary = "수상 생성", description = "수상을 생성합니다.")
    @PostMapping
    public ResponseEntity<Void> createOfficialAward(@RequestBody AdminAwardCreateRequest request) {
        adminAwardService.createOfficialAward(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수상 수정", description = "수상을 수정합니다.")
    @PatchMapping("/{awardId}")
    public ResponseEntity<Void> updateAward(@PathVariable Long awardId, @RequestBody AwardCreateUpdateRequest request) {
        adminAwardService.updateAward(awardId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수상 삭제", description = "수상을 삭제합니다.")
    @DeleteMapping("/{awardId}")
    public ResponseEntity<Void> deleteAward(@PathVariable Long awardId) {
        adminAwardService.deleteAward(awardId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "수상 전체 조회", description = "전체 수상 내역을 조회합니다.")
    @GetMapping
    public ResponseEntity<List<AwardResponse>> getAwards() {
        return ResponseEntity.ok(adminAwardService.getAwards());
    }
}
