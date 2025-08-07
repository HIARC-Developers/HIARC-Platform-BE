package com.hiarc.hiarc.domain.member.dao;

import com.hiarc.hiarc.domain.member.domain.Member;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long>, MemberRepositoryCustom {

    Optional<Member> findByOauthId(String oauthId);

    Optional<Member> findByBojHandle(String bojHandle);
}
