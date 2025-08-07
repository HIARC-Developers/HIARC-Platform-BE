package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterCreateRequest;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterUpdateRequest;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminSemesterService {

    private final SemesterRepository semesterRepository;

    @Transactional
    public void createSemester(SemesterCreateRequest request) {
        if (semesterRepository
                .findBySemesterYearAndSemesterType(request.semesterYear(), request.semesterType())
                .isPresent()) {
            throw new RuntimeException("이미 존재하는 학기입니다.");
        }
        semesterRepository.save(Semester.createSemester(request.semesterYear(), request.semesterType()));
    }

    @Transactional
    public void updateSemester(Long semesterId, SemesterUpdateRequest request) {
        Semester semester =
                semesterRepository.findById(semesterId).orElseThrow(() -> new RuntimeException("존재하지 않는 학기입니다."));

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
