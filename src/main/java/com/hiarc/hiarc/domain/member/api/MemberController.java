package com.hiarc.hiarc.domain.member.api;

import com.hiarc.hiarc.domain.award.application.AwardService;
import com.hiarc.hiarc.domain.award.dto.response.AwardSearchResponse;
import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.global.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Member", description = "Member related APIs")
@RestController
@RequiredArgsConstructor
@RequestMapping("/members")
public class MemberController {

    private final MemberService memberService;
    private final AwardService awardService;

    @Operation(summary = "Get Member Profile", description = "학회원 기본 정보를 조회합니다.")
    @GetMapping("/{memberId}")
    public ResponseEntity<MemberProfileResponse> getMemberProfile(@PathVariable Long memberId) {
        return ResponseEntity.ok(memberService.getMemberProfile(memberId));
    }

    @Operation(summary = "Update Introduction", description = "자기소개를 수정합니다.")
    @PatchMapping("/me/introduction")
    public ResponseEntity<Void> updateIntroduction(
            @AuthenticationPrincipal UserPrincipal userPrincipal, @RequestBody UpdateIntroductionRequest requestDto) {
        memberService.updateIntroduction(userPrincipal.getMemberId(), requestDto, userPrincipal.getMemberId());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Get Hiting Score", description = "하이팅 점수를 조회합니다.")
    @GetMapping("/{memberId}/hiting-score")
    public ResponseEntity<HitingScoreResponse> getHitingScore(@PathVariable Long memberId) {
        return ResponseEntity.ok(memberService.getHitingScore(memberId));
    }

    @Operation(summary = "Get Streak Info", description = "스트릭 정보를 조회합니다.")
    @GetMapping("/{memberId}/streak-info")
    public ResponseEntity<StreakInfoResponse> getStreakInfo(@PathVariable Long memberId) {
        return ResponseEntity.ok(memberService.getStreakInfo(memberId));
    }

    @Operation(summary = "Get Excellent Seasons", description = "하이팅 우수 시즌 목록을 조회합니다.")
    @GetMapping("/{memberId}/excellent-seasons")
    public ResponseEntity<List<ExcellentSeasonResponse>> getExcellentSeasons(@PathVariable Long memberId) {
        return ResponseEntity.ok(memberService.getExcellentSeasons(memberId));
    }

    @Operation(summary = "Get Streak Heatmap", description = "스트릭 히트맵을 조회합니다.")
    @GetMapping("/{memberId}/streak-heatmap")
    public ResponseEntity<StreakHeatmapResponse> getStreakHeatmap(@PathVariable Long memberId) {
        return ResponseEntity.ok(memberService.getStreakHeatmap(memberId));
    }

    @Operation(summary = "Get Current Studies", description = "현재 참여중인 스터디 목록을 조회합니다.")
    @GetMapping("/me/studies/current")
    public ResponseEntity<List<CurrentStudyParticipantResponse>> getCurrentStudies(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(memberService.getCurrentStudies(userPrincipal.getMemberId()));
    }

    @Operation(summary = "Get Past Studies", description = "지난 스터디 목록을 조회합니다.")
    @GetMapping("/me/studies/past")
    public ResponseEntity<Map<Object, List<PastStudyListResponse>>> getPastStudies(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(memberService.getPastStudies(userPrincipal.getMemberId()));
    }

    @Operation(summary = "Get Member Awards", description = "회원의 대회 참여/수상 목록을 조회합니다.")
    @GetMapping("/{memberId}/awards")
    public ResponseEntity<List<AwardSearchResponse>> getMemberAwards(@PathVariable Long memberId) {
        return ResponseEntity.ok(awardService.getAwardsByMemberId(memberId));
    }
}
