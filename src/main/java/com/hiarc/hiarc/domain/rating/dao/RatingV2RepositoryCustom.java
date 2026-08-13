package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingStreakRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * 구 {@link RatingRepositoryCustom} 의 v2 대응물. 메서드 시그니처와 응답 형태는 동일하다.
 *
 * <p><b>왜 이것도 옮겨야 하는가.</b> M2-3 이후 구 {@code rating} 테이블에 점수를 쓰는 경로가 없다 — 배치는 {@code rating_v2} 만
 * 갱신한다. 시즌·이벤트가 없는 기간의 랭킹과 스트릭 랭킹이 이 리포지토리를 쓰므로, 그대로 두면 <b>영구히 멈춘 값</b>을 보여 주게 된다.
 */
public interface RatingV2RepositoryCustom {

    List<RatingScoreRankingResponse> findDivisionRankingBySemester(Division division, Semester semester);

    Page<RatingScoreRankingResponse> findDivisionRankingBySemester(
            Division division, Semester semester, Pageable pageable);

    Page<RatingStreakRankingResponse> findStreakRankingBySemester(Semester semester, Pageable pageable, Season season);

    /** 디비전별 승인 학회원의 레이팅. 스트릭 달성률 계산에 쓴다(구 {@code SemesterMemberRepository.findRatingsBySemesterAndDivision}). */
    List<RatingV2> findAllBySemesterAndDivision(Semester semester, Division division);
}
