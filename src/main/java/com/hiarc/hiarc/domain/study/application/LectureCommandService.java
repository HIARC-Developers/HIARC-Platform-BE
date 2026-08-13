package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.vo.WeeklyStatus;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 강의(회차) 생성·수정·삭제·이동 커맨드 서비스 (구 global/util/LectureUtil — M2-4에서 study 모듈로 이동).
 *
 * <p>회차의 생명주기는 study 도메인이 소유한다. announcement 도메인은 공지 API 계약을 유지하기 위한 파사드일 뿐이며
 * 회차를 직접 만들거나 지우지 않고 이 서비스에 위임한다.
 */
@Service
@RequiredArgsConstructor
public class LectureCommandService {

    private final StudentRepository studentRepository;
    private final LectureRepository lectureRepository;

    /**
     * 회차를 만들어 저장한다. 같은 스터디에 같은 회차 번호가 이미 있으면 {@link ErrorStatus#STUDY_LECTURE_ALREADY_EXISTS}.
     *
     * <p>{@code isPublic} 이 {@code Boolean} 인 것은 의도적이다 — 공지 수정 요청은 이 값을 생략할 수 있고, 그때 회차가
     * {@code null} 공개여부로 만들어지는 것이 이관 전 동작이다. {@code boolean} 으로 좁히면 NPE 로 동작이 바뀐다.
     */
    @Transactional
    public Lecture createLecture(
            Study study, Integer round, Boolean isPublic, String title, LocalDateTime startAt, LocalDateTime endAt) {
        if (lectureRepository.findByStudyAndRound(study, round).isPresent()) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_ALREADY_EXISTS);
        }
        Lecture lecture = Lecture.create(round, isPublic, title, startAt, endAt, study);
        return lectureRepository.save(lecture);
    }

    /**
     * 중복 회차 검사 없이 회차를 만들어 저장한다.
     *
     * <p><b>새 코드에서 쓰지 말 것.</b> 공지의 스터디 교체 경로(및 비스터디 공지 → 스터디 공지 전환)가 이관 전부터 중복 검사를
     * 하지 않아, 대상 스터디에 같은 회차 번호가 이미 있어도 조용히 하나 더 만든다. 그 구멍을 이관 과정에서 메우면 500 이 아니던
     * 요청이 500 이 되므로(순수 이관 위반) 현재 동작을 그대로 옮기기 위해서만 존재한다.
     * 구멍을 막는 순간 이 메서드는 {@link #createLecture} 로 흡수돼 사라져야 한다.
     */
    @Transactional
    public Lecture createLectureWithoutRoundCheck(
            Study study, Integer round, Boolean isPublic, String title, LocalDateTime startAt, LocalDateTime endAt) {
        return lectureRepository.save(Lecture.create(round, isPublic, title, startAt, endAt, study));
    }

    /** 회차 메타(제목·일정·공개여부)를 갱신한다. {@code null} 인 인자는 기존 값을 유지한다. */
    @Transactional
    public void updateLectureMeta(
            Lecture lecture, String title, LocalDateTime startAt, LocalDateTime endAt, Boolean isPublic) {
        if (lecture == null) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }
        lecture.updateTitleAndDateTime(title, startAt, endAt);
        if (isPublic != null) {
            lecture.updateIsPublic(isPublic);
        }
    }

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
