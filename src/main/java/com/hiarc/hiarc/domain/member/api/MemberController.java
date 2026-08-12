package com.hiarc.hiarc.domain.member.api;

import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.recruitment.dto.response.MemberIdResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "회원", description = "회원 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/members")
public class MemberController {

    private final MemberService memberService;

    // ASSOCIATE
    @Operation(summary = "내 프로필 조회", description = "내 프로필을 조회합니다.")
    @GetMapping("/me")
    public ResponseEntity<MemberProfileResponse> getMemberProfile() {
        return ResponseEntity.ok(memberService.getMyProfile());
    }

    // GUEST
    @Operation(summary = "내 회원가입 정보 조회", description = "내 회원가입 정보를 조회합니다. 학회원 신청 시 사용됩니다.")
    @GetMapping("/my-signup-info")
    public ResponseEntity<MySignupInfoResponse> getMySignupInfo() {
        return ResponseEntity.ok(memberService.getMySignupInfo());
    }

    // REGULAR
    @Operation(summary = "핸들로 학회원 ID 조회", description = "핸들로 학회원 ID를 얻습니다.")
    @GetMapping("/search")
    public ResponseEntity<MemberIdResponse> getMemberProfile(@RequestParam String linearSolveHandle) {
        return ResponseEntity.ok(memberService.getMemberId(linearSolveHandle));
    }

    // REGULAR
    @Operation(summary = "회원 프로필 조회", description = "학회원 프로필을 조회합니다.")
    @GetMapping("/{memberId}")
    public ResponseEntity<MemberProfileResponse> getMemberProfile(@PathVariable Long memberId) {
        return ResponseEntity.ok(memberService.getMemberProfile(memberId));
    }

    // ASSOCIATE
    @Operation(summary = "자기소개 수정", description = "자기소개를 수정합니다.")
    @PatchMapping("/me/introduction")
    public ResponseEntity<Void> updateIntroduction(@RequestBody UpdateIntroductionRequest requestDto) {
        memberService.updateIntroduction(requestDto);
        return ResponseEntity.ok().build();
    }
}
