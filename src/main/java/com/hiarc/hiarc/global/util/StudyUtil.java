package com.hiarc.hiarc.global.util;

import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.boj.dto.BojAssignmentScoreboardDto;
import com.hiarc.hiarc.global.boj.dto.BojScoreboardResponseDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class StudyUtil {

    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final LectureRepository lectureRepository;

    @Transactional
    public void updateAssignmentStatus(
            Integer round, Assignment assignment, Study study, BojAssignmentScoreboardDto scoreboards) {
        BojScoreboardResponseDto requiredScoreboard = scoreboards.requiredScoreboard();
        BojScoreboardResponseDto practiceScoreboard = scoreboards.practiceScoreboard();

        int totalRequiredCount = requiredScoreboard.totalProblems();
        int minPracticeCount = assignment.getMinProblemCount();

        // detached 된 study를 다시 merge
        study = studyRepository
                .findById(study.getId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 문제 해결 여부 체크
        List<Student> students = studentRepository.findAllByStudy(study);
        for (Student student : students) {
            String bojHandle = student.getMember().getBojHandle();
            if (!requiredScoreboard.users().containsKey(bojHandle)) {
                continue; // 해당 백준 그룹에 student가 존재하지 않을 경우 continue
            }
            int studentRequiredCount = requiredScoreboard.users().get(bojHandle).solvedCount();
            int studentPracticeCount = practiceScoreboard.users().get(bojHandle).solvedCount();

            // 필수 문제 다 풀고, 지정된 연습 문제 개수 만족하면 과제 완료.
            if (studentRequiredCount == totalRequiredCount && studentPracticeCount >= minPracticeCount) {
                student.updateAssignmentStatus(round, true);
            }
        }

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        lecture.getAssignment().setUpdatable(false);
    }
}
