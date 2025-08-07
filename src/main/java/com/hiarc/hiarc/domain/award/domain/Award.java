package com.hiarc.hiarc.domain.award.domain;

import com.hiarc.hiarc.domain.common.BaseEntity;
import com.hiarc.hiarc.domain.member.domain.Member;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Builder(access = AccessLevel.PRIVATE)
    private Award(
            String organization,
            String name,
            String awardDetail,
            LocalDate awardDate,
            String studentName,
            Boolean isOfficial,
            Member member) {
        this.organization = organization;
        this.name = name;
        this.awardDetail = awardDetail;
        this.awardDate = awardDate;
        this.studentName = studentName;
        this.isOfficial = isOfficial;
        this.member = member;
    }

    public static Award createOfficialAward(
            String organization, String name, String awardDetail, LocalDate awardDate, Member member) {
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
            String organization, String name, String awardDetail, LocalDate awardDate, Member member) {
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

    public void update(String organization, String name, String awardDetail, LocalDate awardDate) {
        this.organization = organization;
        this.name = name;
        this.awardDetail = awardDetail;
        this.awardDate = awardDate;
    }
}
