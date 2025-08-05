package com.hiarc.hiarc.domain.member.domain;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.security.oauth2.core.user.OAuth2User;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    private String bojHandle;

    private String name;

    private String email;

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

    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @JoinColumn(name = "rating_id")
    private Rating rating;

    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SemesterMember> semesterMembers = new ArrayList<>();

    @Builder(access = AccessLevel.PRIVATE)
    private Member(
            String bojHandle,
            String name,
            String email,
            String phoneAddress,
            String studentId,
            Grade grade,
            String oauthId,
            MemberRole memberRole,
            AdminRole adminRole,
            String department,
            Boolean isSignupCompleted,
            Boolean isDoubleMajor,
            AbsenceStatus absenceStatus,
            String introduction,
            Rating rating) {
        this.bojHandle = bojHandle;
        this.name = name;
        this.email = email;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.grade = grade;
        this.oauthId = oauthId;
        this.memberRole = memberRole;
        this.adminRole = adminRole;
        this.department = department;
        this.isSignupCompleted = isSignupCompleted;
        this.isDoubleMajor = isDoubleMajor;
        this.absenceStatus = absenceStatus;
        this.introduction = introduction;
        this.rating = rating;
    }

    public static Member createGuestOf(OAuth2User oAuth2User) {
        return Member.builder()
                .email((String) oAuth2User.getAttributes().get("email"))
                .name((String) oAuth2User.getAttributes().get("name")) // Add this line
                .oauthId(oAuth2User.getName())
                .memberRole(MemberRole.GUEST)
                .adminRole(AdminRole.NONE)
                .isSignupCompleted(false)
                .build();
    }

    public void updateIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public void updateMemberInfo(
            String name,
            String phoneAddress,
            String studentId,
            String department,
            Boolean isDoubleMajor,
            Grade grade,
            AbsenceStatus absenceStatus,
            String bojHandle) {
        this.name = name;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.department = department;
        this.isDoubleMajor = isDoubleMajor;
        this.grade = grade;
        this.absenceStatus = absenceStatus;
        this.bojHandle = bojHandle;
    }

    public Integer getScoreForSeason(Season season) {
        if (this.rating == null || season == null) {
            return 0;
        }
        return rating.getSeasonScores().stream()
                .filter(ss -> ss.getSeason().equals(season))
                .map(SeasonScore::getScore)
                .findFirst()
                .orElse(0);
    }
}
