package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterCreateRequest;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterCreateResponse;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminSemesterService {

    private final SemesterRepository semesterRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterUtil semesterUtil;

    @Transactional
    public SemesterCreateResponse createSemester(SemesterCreateRequest request) {
        if (semesterRepository
                .findBySemesterYearAndSemesterType(request.semesterYear(), request.semesterType())
                .isPresent()) {
            throw new GeneralException(ErrorStatus.SEMESTER_ALREADY_EXISTS);
        }

        Semester newSemester =
                semesterRepository.save(Semester.createSemester(request.semesterYear(), request.semesterType()));

        if (newSemester.getEndDate().isBefore(LocalDate.now())) { // 과거 학기
            newSemester.close();
        } else if (newSemester.getStartDate().isAfter(LocalDate.now())) { // 미래 학기
            newSemester.prepare();
        } else { // 현재 학기. 서비스 초기에만 사용되는 조건문.
            newSemester.start();
        }

        return new SemesterCreateResponse(newSemester.getId());
    }

    public List<SemesterSimpleResponse> getAllSemesters() {
        return semesterRepository.findAll().stream()
                .sorted(Comparator.comparing(Semester::getSemesterYear)
                        .thenComparing(Semester::getSemesterType)) // ordinal
                .map(SemesterSimpleResponse::of)
                .toList();
    }
}
