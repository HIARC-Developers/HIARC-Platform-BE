package com.hiarc.hiarc.domain.recruitment.api;

import com.hiarc.hiarc.domain.recruitment.application.RecruitmentService;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Recruitment", description = "Recruitment related APIs")
@RestController
@RequestMapping("/recruitment")
@RequiredArgsConstructor
public class RecruitmentController {

    private final RecruitmentService recruitmentService;

    @Operation(summary = "학회원 신청", description = "학회원 신청을 진행합니다.")
    @PostMapping("/application")
    public ResponseEntity<Void> applyToClub() {
        recruitmentService.applyToClub();
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "학회원 모집 정보 조회", description = "학회원 모집 기간, 모집 문구를 조회합니다.")
    @GetMapping
    public ResponseEntity<RecruitmentDetailResponse> getRecruitmentDetail() {
        return ResponseEntity.ok(recruitmentService.getRecruitmentDetail());
    }
}
