package com.hiarc.hiarc.domain.award.api;

import com.hiarc.hiarc.domain.award.application.AdminAwardService;
import com.hiarc.hiarc.domain.award.application.AwardService;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.request.OfficialAwardCreateRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Award", description = "Admin Award related APIs")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/awards")
public class AdminAwardController {

    private final AwardService awardService;
    private final AdminAwardService adminAwardService;

    @Operation(summary = "Search Awards", description = "수상을 검색합니다.")
    @GetMapping
    public ResponseEntity<Page<AwardSearchResponse>> searchAwards(AwardSearchRequest request, Pageable pageable) {
        return ResponseEntity.ok(awardService.searchAwards(request, pageable));
    }

    public ResponseEntity<List<AdminAwardService>> getAwards() {
        return ResponseEntity.ok(adminAwardService.getAwards());
    }

    @PostMapping
    public ResponseEntity<Void> createOfficialAward(@RequestBody OfficialAwardCreateRequest request) {
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{awardId}")
    public ResponseEntity<Void> updateAward(
            @PathVariable Long awardId, @RequestBody OfficialAwardCreateRequest request) {
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{awardId}")
    public ResponseEntity<Void> deleteAward(@PathVariable Long awardId) {
        return ResponseEntity.ok().build();
    }
}
