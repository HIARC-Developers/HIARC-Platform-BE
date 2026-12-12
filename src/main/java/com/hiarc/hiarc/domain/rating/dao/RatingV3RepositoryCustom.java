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

/**
 * 학기 단위 레이팅 랭킹. 시즌·이벤트가 없는 기간의 디비전 랭킹과 스트릭 랭킹이 쓴다.
 *
 * <p>메서드 시그니처와 응답 형태는 구 {@code RatingV2RepositoryCustom} 과 같다. 읽는 레이팅만 {@code rating_v3} 로 바뀌었다.
 */
public interface RatingV3RepositoryCustom {

    List<RatingScoreRankingResponse> findDivisionRankingBySemester(Division division, Semester semester);

    Page<RatingScoreRankingResponse> findDivisionRankingBySemester(
            Division division, Semester semester, Pageable pageable);

    Page<RatingStreakRankingResponse> findStreakRankingBySemester(Semester semester, Pageable pageable, Season season);

    /** 디비전별 승인 학회원의 레이팅. 스트릭 달성률 계산에 쓴다. */
    List<RatingV3> findAllBySemesterAndDivision(Semester semester, Division division);
}
