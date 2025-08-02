package com.hiarc.hiarc.domain.recruitment.api;

import com.hiarc.hiarc.domain.recruitment.application.RecruitmentService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
