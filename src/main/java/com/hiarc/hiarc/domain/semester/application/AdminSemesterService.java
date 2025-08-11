package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterCreateRequest;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterUpdateRequest;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterCreateResponse;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminSemesterService {

    private final SemesterRepository semesterRepository;

    @Transactional
    public SemesterCreateResponse createSemester(SemesterCreateRequest request) {
        if (semesterRepository
                .findBySemesterYearAndSemesterType(request.semesterYear(), request.semesterType())
                .isPresent()) {
            throw new GeneralException(ErrorStatus.SEMESTER_ALREADY_EXISTS);
        }
        Semester semester =
                semesterRepository.save(Semester.createSemester(request.semesterYear(), request.semesterType()));
        return new SemesterCreateResponse(semester.getId());
    }

    @Transactional
    public void updateSemester(Long semesterId, SemesterUpdateRequest request) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        semester.update(
                request.getYear(),
                request.getSemesterType(),
                request.getStartDate(),
                request.getEndDate(),
                request.getSemesterStatus());
    }

    public List<SemesterSimpleResponse> getAllSemesters() {
        return semesterRepository.findAll().stream()
                .map(SemesterSimpleResponse::of)
                .toList();
    }
}
