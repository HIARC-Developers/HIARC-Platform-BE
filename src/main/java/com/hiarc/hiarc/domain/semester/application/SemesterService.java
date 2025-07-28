package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SemesterService {

    private final SemesterRepository semesterRepository;

    // TODO: SemesterUtil로 이동
    @Transactional(readOnly = true)
    public Semester getCurrentSemester() {
        LocalDate currentDate = LocalDate.now();
        Integer currentYear = currentDate.getYear();
        Integer currentMonth = currentDate.getMonthValue();
        SemesterType currentSemesterType = SemesterType.of(currentMonth);
        return semesterRepository
                .findBySemesterYearAndSemesterType(currentYear, currentSemesterType)
                .orElseThrow(() -> new RuntimeException("Semester not found"));
    }
}
