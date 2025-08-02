package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterInfoResponse;
import com.hiarc.hiarc.global.util.SemesterUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SemesterService {

    private final SemesterRepository semesterRepository;
    private final SemesterUtil semesterUtil;

    @Transactional
    public SemesterInfoResponse getCurrentSemesterInfo() {
        Semester currentSemester =
                semesterUtil.getCurrentSemester().orElseThrow(() -> new RuntimeException("현재 진행중인 학기가 없습니다."));
        return semesterUtil
                .getCurrentRecruitingSemester()
                .map(recruitingSemester -> SemesterInfoResponse.from(currentSemester, recruitingSemester))
                .orElseGet(() -> SemesterInfoResponse.from(currentSemester));
    }
}
