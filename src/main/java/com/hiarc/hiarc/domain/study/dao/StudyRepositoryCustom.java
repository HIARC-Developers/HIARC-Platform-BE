package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface StudyRepositoryCustom {
    Page<AllStudyResponse> findAllWithInstructor(Long semesterId, String studyName, Pageable pageable);

    Page<AllStudyResponse> findAllWithInstructor(Long semesterId, Pageable pageable);
}
