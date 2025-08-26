package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterInfoResponse;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SemesterService {

    private final SemesterRepository semesterRepository;
    private final SemesterUtil semesterUtil;

    @Transactional
    public List<SemesterSimpleResponse> getAllSemesters() {
        return semesterRepository.findAll().stream()
                .sorted(Comparator.comparing(Semester::getSemesterYear)
                        .thenComparing(Semester::getSemesterType)) // ordinal
                .map(SemesterSimpleResponse::of)
                .toList();
    }

    @Transactional
    public SemesterInfoResponse getCurrentSemesterInfo() {
        Semester currentSemester = semesterUtil
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.CURRENT_SEMESTER_NOT_FOUND));
        return semesterUtil
                .getCurrentRecruitingSemester()
                .map(recruitingSemester -> SemesterInfoResponse.from(currentSemester, recruitingSemester))
                .orElseGet(() -> SemesterInfoResponse.from(currentSemester));
    }
}
