package com.hiarc.hiarc.domain.rating.api;

import com.hiarc.hiarc.domain.rating.application.RatingService;
import com.hiarc.hiarc.domain.rating.dto.response.RatingDivisionRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingInfoResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingOverviewResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingStreakRankingResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "하이팅", description = "하이팅 관련 API")
@RestController
@RequestMapping("/rating")
@RequiredArgsConstructor
public class RatingController {

    private final RatingService ratingService;

    @Operation(summary = "현재 하이팅 정보 조회", description = "현재 진행중인 하이팅 시즌, 이벤트 정보를 조회합니다.")
    @GetMapping("/now")
    public ResponseEntity<RatingInfoResponse> getCurrentRatingInfo() {
        return ResponseEntity.ok(ratingService.getCurrentRatingInfo());
    }

    @Operation(summary = "디비전별 하이팅 랭킹 조회", description = "현재 진행중인 하이팅 시즌의 디비전별 순위를 얻습니다.")
    @GetMapping("/{division}/ranking")
    public ResponseEntity<RatingDivisionRankingResponse> getDivisionRanking(@PathVariable Integer division) {
        return ResponseEntity.ok(ratingService.getDivisionRanking(division));
    }

    @Operation(summary = "스트릭 랭킹 조회", description = "현재 진행중인 하이팅 시즌의 디비전별 순위를 얻습니다")
    @GetMapping("/streak/ranking")
    public ResponseEntity<Page<RatingStreakRankingResponse>> getStreakRanking(Pageable pageable) {
        return ResponseEntity.ok(ratingService.getStreakRanking(pageable));
    }

    @Operation(
            summary = "메인 페이지",
            description = "메인 페이지에 필요한 정보를 전달합니다. 시즌 중에는 시즌 점수(currentSeasonScore) 순, "
                    + "시즌 중이 아니면 총점(totalScore) 순으로 정렬된 랭킹을 내려줍니다. "
                    + "표시 점수는 currentSeasonScore가 null이 아니면 그 값을, null이면 totalScore를 사용합니다.")
    @GetMapping
    public ResponseEntity<RatingOverviewResponse> getRatingOverview() {
        return ResponseEntity.ok(ratingService.getRatingOverview());
    }
}
