package com.hiarc.hiarc.domain.member.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberV3Repository extends JpaRepository<MemberV3, Long> {

    /** 로그인 신원 조회. solved.ac 계정 번호는 바뀌지 않으므로 이 조회가 1차 키다. */
    Optional<MemberV3> findBySolvedAcUserId(Long solvedAcUserId);

    /**
     * 핸들 조회. 대소문자를 무시하는 이 메서드가 유일한 경로다.
     *
     * <p>DB 에는 {@code ux_member_v3_handle} 이 {@code lower(handle)} 유니크로 걸려 있어(V16) 대소문자만 다른 두 회원은 있을 수 없다.
     */
    Optional<MemberV3> findByHandleIgnoreCase(String handle);
}
