package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.StudentStudyService;
import com.hiarc.hiarc.domain.study.dto.response.MyAssignmentStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyAttendanceStatusResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class StudentStudyController {

    private final StudentStudyService studentStudyService;

    @GetMapping("/{studyId}/attendance")
    public ResponseEntity<MyAttendanceStatusResponse> getMyAttendanceStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(studentStudyService.getMyAttendanceStatus(studyId));
    }

    @GetMapping("/{studyId}/assignment")
    public ResponseEntity<MyAssignmentStatusResponse> getMyAssignmentStatus(@PathVariable Long studyId) {
        return ResponseEntity.ok(studentStudyService.getMyAssignmentStatus(studyId));
    }

    @PostMapping("/{studyId}/{round}/attendance")
    public ResponseEntity<Void> attendRound(@PathVariable Long studyId, @PathVariable Integer round) {
        studentStudyService.attendRound(studyId, round);
        return ResponseEntity.ok().build();
    }
}
