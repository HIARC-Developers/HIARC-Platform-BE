package com.hiarc.hiarc.domain.award.dao;

import com.hiarc.hiarc.domain.award.domain.Award;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AwardRepository extends JpaRepository<Award, Long>, AwardRepositoryCustom {

    List<Award> findByMemberId(Long memberId);
}
