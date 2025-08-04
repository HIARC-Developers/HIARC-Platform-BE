package com.hiarc.hiarc.domain.award.api;

import com.hiarc.hiarc.domain.award.application.AwardService;
import com.hiarc.hiarc.domain.award.dto.request.PersonalAwardCreateRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/awards")
@RequiredArgsConstructor
public class AwardController {

    private final AwardService awardService;

    @GetMapping
    public ResponseEntity<List<AwardResponse>> getAwards(@RequestParam(required = false) Long memberId) {
        return ResponseEntity.ok(awardService.getAwards(memberId));
    }

    @PostMapping("/me")
    public ResponseEntity<Void> createMyAward(@RequestBody PersonalAwardCreateRequest request) {
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me")
    public ResponseEntity<List<AwardResponse>> getMyAwards() {
        return ResponseEntity.ok(awardService.getMyAwards());
    }

    @PatchMapping("/{awardId}")
    public ResponseEntity<Void> updateMyAward(
            @PathVariable Long awardId, @RequestBody PersonalAwardCreateRequest request) {
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{awardId}")
    public ResponseEntity<Void> deleteMyAward(@PathVariable Long awardId) {
        return ResponseEntity.ok().build();
    }
}
