package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface StudyRepositoryCustom {
    Page<AllStudyResponse> searchAllStudies(Pageable pageable);

    List<PublicStudyResponse> findPublicStudies();
}
