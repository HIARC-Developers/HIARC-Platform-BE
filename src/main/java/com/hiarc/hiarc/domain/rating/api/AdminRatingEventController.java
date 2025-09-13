package com.hiarc.hiarc.domain.rating.api;

import com.hiarc.hiarc.domain.rating.application.AdminRatingEventService;
import com.hiarc.hiarc.domain.rating.dto.request.RatingEventCreateRequest;
import com.hiarc.hiarc.domain.rating.dto.request.RatingEventUpdateRequest;
import com.hiarc.hiarc.domain.rating.dto.response.RatingEventSimpleResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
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
@RequestMapping("/admin/rating/event")
@RequiredArgsConstructor
public class AdminRatingEventController {

    private final AdminRatingEventService adminRatingEventService;

    @Operation(summary = "하이팅 이벤트 생성", description = "하이팅 새 이벤트를 생성합니다.")
    @PostMapping
    public ResponseEntity<Void> createRatingEvent(@RequestBody @Valid RatingEventCreateRequest request) {
        adminRatingEventService.createRatingEvent(request);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "하이팅 이벤트 수정",
            description =
                    "하이팅 이벤트를 수정합니다. 과거 이벤트의 경우 설명만 수정 가능, 진행중 이벤트의 경우 여기에 종료 시간도 수정 가능, 미래 이벤트의 경우 여기에 시작 시간도 수정 가능.")
    @PatchMapping("/{eventId}")
    public ResponseEntity<Void> updateRatingEvent(
            @PathVariable Long eventId, @RequestBody @Valid RatingEventUpdateRequest request) {
        adminRatingEventService.updateRatingEvent(eventId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "하이팅 역대 이벤트 조회",
            description =
                    "하이팅 역대 시즌을 조회합니다. semesterId가 있을 경우 해당 semester의 이벤트만, seasonId가 있을 경우 해당 season의 이벤트만 조회합니다. 둘 다 있다면 semesterId는 무시하고 seasonId 기준으로 동작합니다.")
    @GetMapping
    public ResponseEntity<List<RatingEventSimpleResponse>> getAllRatingEvents(
            @RequestParam(required = false) Long semesterId, @RequestParam(required = false) Long seasonId) {
        return ResponseEntity.ok(adminRatingEventService.getAllRatingEvents(semesterId, seasonId));
    }

    @Operation(
            summary = "하이팅 특정 이벤트 조회",
            description =
                    "하이팅 특정 이벤트 정보를 조회합니다. (하이팅 역대 이벤트 조회 api에서 반환하는 정보랑 동일하나, 특정 id의 정보만 반환합니다. 추가 정보가 생길수 있기에 분리했습니다.)")
    @GetMapping("/{eventId}")
    public ResponseEntity<RatingEventSimpleResponse> getRatingEvent(@PathVariable Long eventId) {
        return ResponseEntity.ok(adminRatingEventService.getRatingEvent(eventId));
    }

    @Operation(summary = "하이팅 특정 이벤트 랭킹 조회", description = "하이팅 특정 이벤트 랭킹을 조회합니다.")
    @GetMapping("/{eventId}/ranking")
    public ResponseEntity<Page<RatingScoreRankingResponse>> getRatingEventRanking(
            @PathVariable Long eventId, Pageable pageable) {
        return ResponseEntity.ok(adminRatingEventService.getRatingEventRanking(eventId, pageable));
    }
}
