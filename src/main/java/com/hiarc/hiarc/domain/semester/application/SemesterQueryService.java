package com.hiarc.hiarc.domain.semester.application;

import static com.hiarc.hiarc.domain.semester.domain.SemesterType.*;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 학기 조회 애플리케이션 서비스 (구 global/util/SemesterUtil — M2-1에서 semester 모듈로 이동). */
@Service
@RequiredArgsConstructor
public class SemesterQueryService {

    private final SemesterRepository semesterRepository;

    @Transactional(readOnly = true)
    public Optional<Semester> findSemesterFrom(LocalDateTime localDateTime) {
        Integer semesterYear = localDateTime.getYear();
        int semesterMonth = localDateTime.getMonthValue();
        SemesterType semesterType = SemesterType.of(semesterMonth);
        if (semesterMonth < 3) {
            semesterYear--;
        }
        return semesterRepository.findBySemesterYearAndSemesterType(semesterYear, semesterType);
    }

    @Transactional(readOnly = true)
    public Optional<Semester> findPreviousSemester(Semester semester) {
        Integer semesterYear = semester.getSemesterYear();
        SemesterType semesterType = semester.getSemesterType();
        Integer previousYear = semesterType == FIRST ? semesterYear - 1 : semesterYear;
        SemesterType previousSemesterType = semesterType == FIRST ? SECOND : FIRST;
        return semesterRepository.findBySemesterYearAndSemesterType(previousYear, previousSemesterType);
    }

    @Transactional(readOnly = true)
    public Optional<Semester> findNextSemester(Semester semester) {
        Integer semesterYear = semester.getSemesterYear();
        SemesterType semesterType = semester.getSemesterType();
        Integer nextYear = semesterType == SECOND ? semesterYear + 1 : semesterYear;
        SemesterType nextSemesterType = semesterType == SECOND ? FIRST : SECOND;
        return semesterRepository.findBySemesterYearAndSemesterType(nextYear, nextSemesterType);
    }

    @Transactional(readOnly = true)
    public Optional<Semester> getCurrentSemester() {
        return semesterRepository.findBySemesterStatus(ActiveStatus.IN_PROGRESS);
    }

    // 현재 모집 중인 학기는 1개라고 가정한다.
    @Transactional(readOnly = true)
    public Optional<Semester> getCurrentRecruitingSemester() {
        return semesterRepository.findAll().stream()
                .filter(Semester::isRecruitingNow)
                .findFirst();
    }

    public DateRange getDateRangeByYearAndType(Integer year, SemesterType semesterType) {
        LocalDate startDate;
        LocalDate endDate;

        if (semesterType == FIRST) {
            // 1학기: 해당 년도 3월 1일 ~ 8월 31일
            startDate = LocalDate.of(year, 3, 1);
            endDate = LocalDate.of(year, 8, 31);
        } else if (semesterType == SECOND) {
            // 2학기: 해당 년도 9월 1일 ~ 다음 해 2월 마지막 날
            startDate = LocalDate.of(year, 9, 1);
            // 윤년을 고려하여 다음 해 2월의 마지막 날짜를 정확히 계산합니다.
            endDate = LocalDate.of(year + 1, 2, 1).with(TemporalAdjusters.lastDayOfMonth());
        } else {
            // 유효하지 않은 학기 타입일 경우 예외 처리
            throw new IllegalArgumentException("유효하지 않은 학기 타입입니다: " + semesterType);
        }

        return new DateRange(startDate, endDate);
    }
}
