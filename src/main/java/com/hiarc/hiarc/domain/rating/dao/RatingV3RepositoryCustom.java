package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingStreakRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** 학기 단위 레이팅 랭킹. 스트릭 랭킹과 시즌·이벤트가 없는 기간의 디비전 랭킹용 */
public interface RatingV3RepositoryCustom {

    List<RatingScoreRankingResponse> findDivisionRankingBySemester(Division division, Semester semester);

    Page<RatingScoreRankingResponse> findDivisionRankingBySemester(
            Division division, Semester semester, Pageable pageable);

    Page<RatingStreakRankingResponse> findStreakRankingBySemester(Semester semester, Pageable pageable, Season season);

    List<RatingV3> findAllBySemesterAndDivision(Semester semester, Division division);
}
