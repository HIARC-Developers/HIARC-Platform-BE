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
import lombok.*;
import org.springframework.security.oauth2.core.user.OAuth2User;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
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

    public com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse calculateStreakHeatmap() {
        String bitStream = this.getRating().getStreak().getBitStream();

        if (bitStream == null || bitStream.isEmpty()) {
            return com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse.builder()
                    .totalActiveDays(0)
                    .currentStreak(0)
                    .longestStreak(0)
                    .solvedDates(java.util.List.of())
                    .build();
        }

        java.time.LocalDate today = java.time.LocalDate.now();
        java.util.List<String> solvedDates = new java.util.ArrayList<>();
        int totalActiveDays = 0;
        int longestStreak = 0;
        int currentStreak = 0;

        for (int i = 0; i < bitStream.length(); i++) {
            if (bitStream.charAt(i) == '1') {
                java.time.LocalDate date = today.minusDays(i);
                solvedDates.add(date.format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE));
                totalActiveDays++;
                currentStreak++;
            } else {
                if (currentStreak > longestStreak) {
                    longestStreak = currentStreak;
                }
                currentStreak = 0;
            }
        }
        if (currentStreak > longestStreak) {
            longestStreak = currentStreak;
        }

        return com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse.builder()
                .totalActiveDays(totalActiveDays)
                .currentStreak(this.getRating().getStreak().getCurrentStreak())
                .longestStreak(longestStreak)
                .solvedDates(solvedDates)
                .build();
    }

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
            String bojHandle,
            Rating rating) {
        this.name = name;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.department = department;
        this.isDoubleMajor = isDoubleMajor;
        this.grade = grade;
        this.absenceStatus = absenceStatus;
        this.bojHandle = bojHandle;
        this.rating = rating;
    }

    public void completeSignup() {
        this.isSignupCompleted = true;
    }

    public void updateMemberRole(MemberRole memberRole) {
        this.memberRole = memberRole;
    }

    public void updateAdminRole(AdminRole adminRole) {
        this.adminRole = adminRole;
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

    @Builder.Default
    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SemesterMember> semesterMembers = new ArrayList<>();
}
