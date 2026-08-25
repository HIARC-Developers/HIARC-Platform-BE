package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardUser;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * LinearSolve 스코어보드 기반 과제 완료 반영 서비스.
 *
 * <p>필수·선택 문제셋은 LinearSolve 에서 <b>과제 2건</b>이라 스코어보드도 두 개를 받는다(명세 §4.3). 두 응답을 <b>모두 받은 뒤</b> 여기로 들어온다
 * — 부분 실패로 절반만 반영되는 일이 없도록 조회는 호출부({@link StudyAsyncService})가 끝내 놓는다.
 *
 * <p><b>핸들 매칭은 소문자 기준이다.</b> LinearSolve 는 조회를 대소문자 무관으로 받고 응답에는 정규화된 핸들을 준다. 예전 구현은 맵 키 정확 일치라
 * 대소문자가 어긋나면 조용히 채점에서 누락됐다 — 회원 조회가 {@code findByLinearSolveHandleIgnoreCase} 로 일원화돼 있으므로 이 경로도 같은 축에
 * 맞춘다.
 */
@Service
@RequiredArgsConstructor
public class StudyAssignmentService {

    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final LectureRepository lectureRepository;

    @Transactional
    public void updateAssignmentStatus(
            Integer round,
            Assignment assignment,
            Study study,
            ScoreboardResponse required,
            ScoreboardResponse practice) {
        // 명세가 total_problems 를 별도 필드로 준다. problems().size() 로 대신하지 않는다 —
        // 스코어보드가 문제 목록을 잘라서 주더라도 완료 기준은 흔들리면 안 된다.
        if (required.totalProblems() == null) {
            throw new GeneralException(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
        }
        int totalRequiredCount = required.totalProblems();
        int minPracticeCount = assignment.getMinProblemCount();

        Map<String, ScoreboardUser> requiredByHandle = byLowerCaseHandle(required);
        Map<String, ScoreboardUser> practiceByHandle = byLowerCaseHandle(practice);

        // detached 된 study를 다시 merge
        study = studyRepository
                .findById(study.getId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 문제 해결 여부 체크
        List<Student> students = studentRepository.findAllByStudy(study);
        for (Student student : students) {
            String handle = normalize(student.getMember().getLinearSolveHandle());
            ScoreboardUser requiredResult = handle == null ? null : requiredByHandle.get(handle);
            if (requiredResult == null) {
                continue; // 필수 과제 스코어보드에 없는 학생 = 참여하지 않았다
            }
            int studentRequiredCount = solvedCountOf(requiredResult);
            // 선택 과제에 참여하지 않았으면 0문제로 본다. 예전에는 여기서 null 을 역참조해 NPE 가 났고,
            // 호출부가 @Async 라 그 예외는 아무 로그 없이 삼켜졌다 — 이후 학생은 채점되지 않은 채 과제만 잠겼다.
            int studentPracticeCount = solvedCountOf(practiceByHandle.get(handle));

            // 필수 문제 다 풀고, 지정된 연습 문제 개수 만족하면 과제 완료.
            if (studentRequiredCount == totalRequiredCount && studentPracticeCount >= minPracticeCount) {
                student.updateAssignmentStatus(round, true);
            }
        }

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        lecture.getAssignment().lockUpdate();
    }

    /** 스코어보드의 {@code users} 를 소문자 키로 정규화한 사본. 키가 충돌하면 먼저 온 값을 남긴다. */
    private static Map<String, ScoreboardUser> byLowerCaseHandle(ScoreboardResponse scoreboard) {
        Map<String, ScoreboardUser> byHandle = new HashMap<>();
        scoreboard.users().forEach((handle, user) -> {
            String key = normalize(handle);
            if (key != null) {
                byHandle.putIfAbsent(key, user);
            }
        });
        return byHandle;
    }

    private static String normalize(String handle) {
        return handle == null ? null : handle.toLowerCase(Locale.ROOT);
    }

    private static int solvedCountOf(ScoreboardUser user) {
        return user == null || user.solvedCount() == null ? 0 : user.solvedCount();
    }
}
