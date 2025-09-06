package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.boj.BojService;
import com.hiarc.hiarc.global.boj.dto.BojAssignmentScoreboardDto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StudyAsyncService {

    private final BojService bojService;
    private final InstructorStudyService instructorStudyService;
    private final StudentRepository studentRepository;

    @Async("bojScrapingExecutor")
    public void scrapeAndProcessAssignments(Integer round, Assignment assignment, Study study) {
        String requiredUrl = assignment.getRequiredProblemUrl();
        String practiceUrl = assignment.getPracticeProblemUrl();

        // 필수/연습 문제 동시 스크래핑
        BojAssignmentScoreboardDto scoreboards = bojService.scrapeBojAssignmentScoreboards(requiredUrl, practiceUrl);

        instructorStudyService.updateAssignmentStatus(round, assignment, study, scoreboards);
    }
}
