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

    private String organization;

    private String name;

    private String rank;

    private LocalDate awardDate;

    private String studentName;

    private Boolean isOfficial;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Builder(access = AccessLevel.PRIVATE)
    private Award(
            String organization,
            String name,
            String rank,
            LocalDate awardDate,
            String studentName,
            Boolean isOfficial,
            Member member) {
        this.organization = organization;
        this.name = name;
        this.rank = rank;
        this.awardDate = awardDate;
        this.studentName = studentName;
        this.isOfficial = isOfficial;
        this.member = member;
    }

    public static Award createOfficialAward(
            String organization, String name, String rank, LocalDate awardDate, Member member) {
        return Award.builder()
                .organization(organization)
                .name(name)
                .rank(rank)
                .awardDate(awardDate)
                .studentName(member.getName())
                .isOfficial(true)
                .member(member)
                .build();
    }

    public static Award createPersonalAward(
            String organization, String name, String rank, LocalDate awardDate, Member member) {
        return Award.builder()
                .organization(organization)
                .name(name)
                .rank(rank)
                .awardDate(awardDate)
                .studentName(member.getName())
                .isOfficial(false)
                .member(member)
                .build();
    }
}
