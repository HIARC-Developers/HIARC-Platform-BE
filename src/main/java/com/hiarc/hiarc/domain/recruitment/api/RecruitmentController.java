package com.hiarc.hiarc.domain.recruitment.api;

import com.hiarc.hiarc.domain.recruitment.application.RecruitmentService;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "학회원 신청", description = "학회원 신청 관련 API")
@RestController
@RequestMapping("/recruitment")
@RequiredArgsConstructor
public class RecruitmentController {

    private final RecruitmentService recruitmentService;

    /*
        @Operation(summary = "학회원 신청", description = "학회원 신청을 진행합니다.")
        @PostMapping("/application")
        public ResponseEntity<RecruitmentApplyResponse> applyToClub() {
            return ResponseEntity.ok(recruitmentService.applyToClub());
        }
    */

    // GUEST
    @Operation(summary = "학회 신청 정보 조회", description = "학회원 신청 후의 안내사항을 다시 조회합니다.")
    @GetMapping("/application")
    public ResponseEntity<RecruitmentApplyResponse> getApplicationInfo() {
        return ResponseEntity.ok(recruitmentService.getApplicationInfo());
    }

    // GUEST
    @Operation(summary = "학회 가입 알림 확인", description = "학회 가입 알림을 확인했기에, 알림을 읽음 처리합니다.")
    @PatchMapping("/{semesterId}/notification/read")
    public ResponseEntity<Void> readNotification(@PathVariable Long semesterId) {
        recruitmentService.readNotification(semesterId);
        return ResponseEntity.ok().build();
    }
}
