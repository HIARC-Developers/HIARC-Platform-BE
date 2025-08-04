package com.hiarc.hiarc.domain.award.api;

import com.hiarc.hiarc.domain.award.application.AdminAwardService;
import com.hiarc.hiarc.domain.award.dto.request.OfficialAwardCreateRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/awards")
@RequiredArgsConstructor
public class AdminAwardController {

    private final AdminAwardService adminAwardService;

    @GetMapping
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
