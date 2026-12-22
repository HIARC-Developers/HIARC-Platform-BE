package com.hiarc.hiarc.domain.member.domain;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * solved.ac 전환 전 회원(구 {@code member} 테이블). 지난 기록을 표시할 때만 읽는다.
 *
 * <p>#196 이후 이 테이블에는 쓰지 않는다. {@link Immutable} 이라 필드를 바꿔도 UPDATE 가 나가지 않고, 쓰기 메서드도 두지 않는다. 새 회원
 * {@link MemberV3} 와 이어 붙이지 않으므로 두 엔티티 사이에 연관이 없다.
 *
 * <p>표시와 구 레이팅 랭킹 조회에 필요한 컬럼만 매핑한다. {@code oauth_provider}, {@code oauth_id}, 설문 컬럼 같은 나머지 컬럼은 DB 에
 * 그대로 있고, Hibernate {@code validate} 는 매핑하지 않은 컬럼을 문제 삼지 않는다.
 */
@Getter
@Entity
@Immutable
@Table(name = "member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LegacyMember {

    @Id
    @Column(name = "member_id")
    private Long id;

    /**
     * 전환 전 로그인 서비스의 핸들. solved.ac 핸들과 이름공간이 달라 같은 문자열이어도 같은 사람이라는 보장이 없다.
     *
     * <p>더 오래된 Google 로그인 회원의 값은 {@code [GOOGLE]} 로 시작한다. 중복 판정에 걸리지 않게 V14 가 붙인 표식이고 실제 핸들이 아니다.
     * 핸들이 없던 회원에게는 붙이지 않아 {@code null} 로 남아 있다.
     */
    @Column(name = "linear_solve_handle")
    private String handle;

    private String name;
    private String email;
    private String phoneAddress;
    private String studentId;
    private String department;

    /** 전환 시점에 멈춘 등급. 구 레이팅 랭킹의 대상 판정에만 쓴다. */
    @Enumerated(EnumType.STRING)
    private MemberRole memberRole;
}
