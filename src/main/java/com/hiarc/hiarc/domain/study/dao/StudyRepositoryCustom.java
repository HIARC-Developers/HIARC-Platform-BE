package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import java.util.List;

public interface StudyRepositoryCustom {
    List<PublicStudyResponse> findPublicStudies();

    List<Study> findPublicStudiesAsEntity();
}
