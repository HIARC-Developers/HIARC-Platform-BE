package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.vo.WeeklyStatus;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 강의(회차) 삭제·이동 커맨드 서비스 (구 global/util/LectureUtil — M2-4에서 study 모듈로 이동). */
@Service
@RequiredArgsConstructor
public class LectureCommandService {

    private final StudentRepository studentRepository;
    private final LectureRepository lectureRepository;

    @Transactional
    public void deleteLecture(Lecture lecture) {
        List<Student> students = studentRepository.findAllByStudy(lecture.getStudy());
        for (Student student : students) {
            WeeklyStatus assignment = student.getAssignment();
            assignment.updateStatus(lecture.getRound(), false);
            WeeklyStatus attendance = student.getAttendance();
            attendance.updateStatus(lecture.getRound(), false);
        }
        lectureRepository.delete(lecture);
    }

    @Transactional
    public void moveWeeklyStatus(Lecture before, Lecture after) {
        if (before == null || after == null) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }
        if (before.getStudy() != after.getStudy()) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }
        if (before == after) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }
        List<Student> students = studentRepository.findAllByStudy(before.getStudy());
        for (Student student : students) {
            WeeklyStatus assignment = student.getAssignment();
            WeeklyStatus attendance = student.getAttendance();
            // 옮길 값은 before 비트를 지우기 전에 모두 읽어 둔다 — 지운 뒤 읽으면 항상 false 가 옮겨진다.
            boolean assignmentDone = assignment.isActive(before.getRound());
            boolean attended = attendance.isActive(before.getRound());

            assignment.updateStatus(after.getRound(), assignmentDone);
            assignment.updateStatus(before.getRound(), false);
            attendance.updateStatus(after.getRound(), attended);
            attendance.updateStatus(before.getRound(), false);
        }
    }
}
