package com.hiarc.hiarc.domain.member.dao;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberV3Repository extends JpaRepository<MemberV3, Long> {

    /** 로그인 신원 조회의 1차 키. solved.ac 계정 번호는 바뀌지 않음 */
    Optional<MemberV3> findBySolvedAcUserId(Long solvedAcUserId);

    /**
     * 핸들 조회는 대소문자를 무시하는 이 메서드로만 수행. {@code ux_member_v3_handle} 이 {@code lower(handle)} 유니크라(V16)
     * 대소문자만 다른 두 회원은 존재 불가
     */
    Optional<MemberV3> findByHandleIgnoreCase(String handle);

    /** 이메일 인증 시 다른 회원과의 중복 확인용. 같은 사람이라도 새 신원으로 다시 인증하므로 구 회원은 조회하지 않음 */
    Optional<MemberV3> findByEmail(String email);

    /** 가입 신청 시 학번 중복 확인용. 구 회원은 조회하지 않음 */
    Optional<MemberV3> findByStudentId(String studentId);

    List<MemberV3> findByMemberRoleIn(Collection<MemberRole> memberRoles);
}
