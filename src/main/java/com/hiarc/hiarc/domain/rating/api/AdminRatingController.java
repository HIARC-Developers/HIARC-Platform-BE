package com.hiarc.hiarc.domain.rating.api;

import com.hiarc.hiarc.domain.rating.application.AdminRatingService;
import com.hiarc.hiarc.domain.rating.dto.response.MemberRatingInfoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin 하이팅 관리", description = "운영진 하이팅 관리 관련 API")
@RestController
@RequestMapping("/admin/rating")
@RequiredArgsConstructor
public class AdminRatingController {

    private final AdminRatingService adminRatingService;

    @Operation(
            summary = "특정 멤버 하이팅 정보 확인",
            description = "특정 멤버의 하이팅 정보를 확인합니다. level별 푼 문제 수, 하이팅 점수를 얻습니다. 두 파라미터 모두 보낼 경우 memberId 를 기반으로 동작합니다.")
    @GetMapping("/members")
    public ResponseEntity<MemberRatingInfoResponse> getMemberRating(
            @RequestParam(required = false) Long memberId, @RequestParam(required = false) String linearSolveHandle) {
        return ResponseEntity.ok(adminRatingService.getMemberRating(memberId, linearSolveHandle));
    }
}
