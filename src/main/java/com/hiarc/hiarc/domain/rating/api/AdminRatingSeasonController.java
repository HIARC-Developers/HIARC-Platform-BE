package com.hiarc.hiarc.domain.rating.api;

import com.hiarc.hiarc.domain.rating.application.AdminRatingSeasonService;
import com.hiarc.hiarc.domain.rating.dto.request.RatingSeasonCreateRequest;
import com.hiarc.hiarc.domain.rating.dto.request.RatingSeasonUpdateRequest;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingSeasonSimpleResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin 하이팅 관리", description = "운영진 하이팅 관리 관련 API")
@RestController
@RequestMapping("/admin/rating/season")
@RequiredArgsConstructor
public class AdminRatingSeasonController {

    private final AdminRatingSeasonService adminRatingSeasonService;

    @Operation(summary = "하이팅 시즌 생성", description = "하이팅 새 시즌을 생성합니다.")
    @PostMapping
    public ResponseEntity<Void> createRatingSeason(@RequestBody @Valid RatingSeasonCreateRequest request) {
        adminRatingSeasonService.createRatingSeason(request);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "하이팅 시즌 수정",
            description =
                    "하이팅 시즌을 수정합니다. 과거 시즌의 경우 설명만 수정 가능, 진행중 시즌의 경우 여기에 종료 시간도 수정 가능, 미래 시즌의 경우 여기에 시작 시간도 수정 가능.")
    @PatchMapping("/{seasonId}")
    public ResponseEntity<Void> updateRatingSeason(
            @PathVariable Long seasonId, @RequestBody RatingSeasonUpdateRequest request) {
        adminRatingSeasonService.updateRatingSeason(seasonId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "하이팅 역대 시즌 조회", description = "하이팅 역대 시즌을 조회합니다. semesterId가 있을 경우 해당 semester의 시즌만 조회합니다.")
    @GetMapping
    public ResponseEntity<List<RatingSeasonSimpleResponse>> getAllRatingSeasons(
            @RequestParam(required = false) Long semesterId) {
        return ResponseEntity.ok(adminRatingSeasonService.getAllRatingSeasons(semesterId));
    }

    @Operation(
            summary = "하이팅 특정 시즌 조회",
            description =
                    "하이팅 특정 시즌 정보를 조회합니다. (하이팅 역대 시즌 조회 api에서 반환하는 정보랑 동일하나, 특정 id의 정보만 반환합니다. 추가 정보가 생길수 있기에 분리했습니다.)")
    @GetMapping("/{seasonId}")
    public ResponseEntity<RatingSeasonSimpleResponse> getRatingSeason(@PathVariable Long seasonId) {
        return ResponseEntity.ok(adminRatingSeasonService.getRatingSeason(seasonId));
    }

    @Operation(summary = "하이팅 특정 시즌 랭킹 조회", description = "하이팅 특정 시즌 랭킹을 조회합니다. division 파라미터를 통해 특정 디비전만 조회 가능합니다.")
    @GetMapping("/{seasonId}/ranking")
    public ResponseEntity<Page<RatingScoreRankingResponse>> getRatingSeasonRanking(
            @PathVariable Long seasonId, @RequestParam(required = false) Integer division, Pageable pageable) {
        return ResponseEntity.ok(adminRatingSeasonService.getRatingSeasonRanking(seasonId, division, pageable));
    }
}
