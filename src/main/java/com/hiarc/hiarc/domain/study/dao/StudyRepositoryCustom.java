package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface StudyRepositoryCustom {
    List<PublicStudyResponse> findPublicStudies();

    List<Study> findPublicStudiesAsEntity();

    Page<AllStudyResponse> findAllWithInstructor(Long semesterId, String studyName, Pageable pageable);

    Page<AllStudyResponse> findAllWithInstructor(Long semesterId, Pageable pageable);
}
