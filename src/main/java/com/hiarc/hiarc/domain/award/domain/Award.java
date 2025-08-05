package com.hiarc.hiarc.domain.award.domain;

import com.hiarc.hiarc.domain.member.domain.Member;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Award {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "award_id")
    private Long id;

    private LocalDate competitionDate; // 대회 개최 일자

    private String competitionName; // 대회 이름

    private String awardDetail; // 수상의 자세한 내용 (예: 3등, 본선 진출 등)

    @Enumerated(EnumType.STRING)
    private AwardType awardType; // 대회 종류 (UCPC, ICPC 등)

    @Enumerated(EnumType.STRING)
    private AwardStatus awardStatus; // 참여/수상 여부

    private String organizer; // 주최 단체명

    private String adminHandle; // 대회를 만든 운영진의 핸들명

    private String prize; // 상금/상품

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    public void update(
            java.time.LocalDate competitionDate,
            String competitionName,
            String awardDetail,
            AwardType awardType,
            AwardStatus awardStatus,
            String organizer,
            String prize) {
        this.competitionDate = competitionDate;
        this.competitionName = competitionName;
        this.awardDetail = awardDetail;
        this.awardType = awardType;
        this.awardStatus = awardStatus;
        this.organizer = organizer;
        this.prize = prize;
    }
}
