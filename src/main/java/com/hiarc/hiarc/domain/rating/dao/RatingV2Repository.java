package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RatingV2Repository extends JpaRepository<RatingV2, Long>, RatingV2RepositoryCustom {

    Optional<RatingV2> findByMember(Member member);

    /**
     * 핸들로 레이팅을 찾는다.
     *
     * <p><b>{@code IgnoreCase} 인 이유:</b> LinearSolve 는 핸들 조회를 대소문자 무관으로 받고 응답에 정규화된 핸들을 준다. 배치가 응답을
     * 회원에 되매길 때 대소문자가 달라 못 찾는 일이 없어야 한다. 이슈 1 이 애플리케이션 전체를 {@code IgnoreCase} 로 일원화했고
     * ({@code MemberRepository.findByLinearSolveHandleIgnoreCase}) V7 이 {@code lower(linear_solve_handle)} 유니크
     * 인덱스로 DB 축까지 맞춰 뒀다 — 그래서 이 조회는 결정적이다.
     */
    Optional<RatingV2> findByMemberLinearSolveHandleIgnoreCase(String linearSolveHandle);

    /** 배치가 학기 학회원 목록의 레이팅을 한 번에 읽는 경로. N+1 을 피한다. */
    List<RatingV2> findAllByMemberIn(Collection<Member> members);
}
