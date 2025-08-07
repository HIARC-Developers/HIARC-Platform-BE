package com.hiarc.hiarc.domain.award.api;

import com.hiarc.hiarc.domain.award.application.AwardService;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Award", description = "Award related APIs")
@RestController
@RequestMapping("/awards")
@RequiredArgsConstructor
public class AwardController {

    private final AwardService awardService;

    @Operation(summary = "Search Awards", description = "수상을 검색합니다.")
    @GetMapping
    public ResponseEntity<Page<AwardResponse>> searchAwards(AwardSearchRequest request, Pageable pageable) {
        return ResponseEntity.ok(awardService.searchAwards(request, pageable));
    }

    @Operation(summary = "Create my Award", description = "내 수상을 생성합니다.")
    @PostMapping("/me")
    public ResponseEntity<Void> createMyAward(@RequestBody AwardCreateUpdateRequest request) {
        awardService.createPersonalAward(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Get my Award", description = "내 수상을 조회합니다.")
    @GetMapping("/me")
    public ResponseEntity<List<AwardResponse>> getMyAwards() {
        return ResponseEntity.ok(awardService.getMyAwards());
    }

    @Operation(summary = "Update my Award", description = "내 수상을 수정합니다.")
    @PatchMapping("/{awardId}")
    public ResponseEntity<Void> updateMyAward(
            @PathVariable Long awardId, @RequestBody AwardCreateUpdateRequest request) {
        awardService.updateMyAward(awardId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Delete my Award", description = "내 수상을 삭제합니다.")
    @DeleteMapping("/{awardId}")
    public ResponseEntity<Void> deleteMyAward(@PathVariable Long awardId) {
        awardService.deleteMyAward(awardId);
        return ResponseEntity.ok().build();
    }
}
