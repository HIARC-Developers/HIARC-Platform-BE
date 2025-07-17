package com.hiarc.hiarc.domain.member.domain;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    private String bojHandle;

    private String phoneAddress;

    private String studentId;

    @Enumerated(EnumType.STRING)
    private Grade grade;

    private String oauthId;

    @Enumerated(EnumType.STRING)
    private MemberRole memberRole;

    @Enumerated(EnumType.STRING)
    private AdminRole adminRole;

    private String department;

    private Boolean isSignupCompleted;

    private Boolean isDoubleMajor;

    @Enumerated(EnumType.STRING)
    private AbsenceStatus absenceStatus;

    private String introduction;

    @OneToOne(fetch = FetchType.LAZY)
    private Rating rating;
}
