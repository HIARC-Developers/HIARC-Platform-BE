package com.hiarc.hiarc.global.util;

import static com.hiarc.hiarc.domain.semester.domain.SemesterType.*;

import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class SemesterUtil {

    private final SemesterRepository semesterRepository;

    @Transactional(readOnly = true)
    public Optional<Semester> findPreviousSemester(Semester semester) {
        Integer semesterYear = semester.getSemesterYear();
        SemesterType semesterType = semester.getSemesterType();
        Integer previousYear = semesterType == FIRST ? semesterYear - 1 : semesterYear;
        SemesterType previousSemesterType = semesterType == FIRST ? SECOND : FIRST;
        return semesterRepository.findBySemesterYearAndSemesterType(previousYear, previousSemesterType);
    }

    @Transactional(readOnly = true)
    public Optional<Semester> getCurrentSemester() {
        LocalDate currentDate = LocalDate.now();
        Integer currentYear = currentDate.getYear();
        Integer currentMonth = currentDate.getMonthValue();
        SemesterType currentSemesterType = of(currentMonth);
        return semesterRepository.findBySemesterYearAndSemesterType(currentYear, currentSemesterType);
    }

    // 현재 모집 중인 학기는 1개라고 가정한다.
    @Transactional(readOnly = true)
    public Optional<Semester> getCurrentRecruitingSemester() {
        return semesterRepository.findAll().stream()
                .filter(semester -> semester.getRecruitment().isRecruitingNow())
                .findFirst();
    }
}
