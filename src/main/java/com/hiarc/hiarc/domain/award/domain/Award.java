package com.hiarc.hiarc.domain.award.domain;

import com.hiarc.hiarc.domain.common.BaseEntity;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Award extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "award_id")
    private Long id;

    // 주최명
    private String organization;

    // 대회명
    private String name;

    // 수상 (null일경우 참여만. 이외의 경우 금상, 본선 진출)
    private String awardDetail;

    // 개최 일자
    private LocalDate awardDate;

    // 아카이브용 학생명
    private String studentName;

    // 학회 관리 수상 실적 여부
    private Boolean isOfficial;

    /** 수상자. #196 이후 등록한 수상만 채워진다. 전환 전 수상자는 {@code member_id}(구 회원)에 남아 있다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_v3_id")
    private MemberV3 member;

    @Builder(access = AccessLevel.PRIVATE)
    private Award(
            String organization,
            String name,
            String awardDetail,
            LocalDate awardDate,
            String studentName,
            Boolean isOfficial,
            MemberV3 member) {
        this.organization = organization;
        this.name = name;
        this.awardDetail = awardDetail;
        this.awardDate = awardDate;
        this.studentName = studentName;
        this.isOfficial = isOfficial;
        this.member = member;
    }

    public static Award createOfficialAward(
            String organization, String name, String awardDetail, LocalDate awardDate, MemberV3 member) {
        return Award.builder()
                .organization(organization)
                .name(name)
                .awardDetail(awardDetail)
                .awardDate(awardDate)
                .studentName(member.getName())
                .isOfficial(true)
                .member(member)
                .build();
    }

    public static Award createPersonalAward(
            String organization, String name, String awardDetail, LocalDate awardDate, MemberV3 member) {
        return Award.builder()
                .organization(organization)
                .name(name)
                .awardDetail(awardDetail)
                .awardDate(awardDate)
                .studentName(member.getName())
                .isOfficial(false)
                .member(member)
                .build();
    }

    /** 이 회원의 수상인가. 회원 번호로 비교한다. 전환 전 수상은 {@code member} 가 비어 있어 누구의 것도 아니다. */
    public boolean isOwnedBy(Long memberId) {
        return member != null && memberId != null && memberId.equals(member.getId());
    }

    public void update(String organization, String name, String awardDetail, LocalDate awardDate) {
        this.organization = organization;
        this.name = name;
        this.awardDetail = awardDetail;
        this.awardDate = awardDate;
    }
}
