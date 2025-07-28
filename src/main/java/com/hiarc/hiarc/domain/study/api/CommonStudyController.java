package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dto.response.MyStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class CommonStudyController {

    private final CommonStudyService commonStudyService;

    @GetMapping("/")
    public ResponseEntity<List<PublicStudyResponse>> getPublicStudy() {
        return ResponseEntity.ok(commonStudyService.getPublicStudy());
    }

    @GetMapping("/me")
    public ResponseEntity<MyStudyInfoResponse> getMyStudyInfo() {
        return ResponseEntity.ok(commonStudyService.getMyStudyInfo());
    }
}
