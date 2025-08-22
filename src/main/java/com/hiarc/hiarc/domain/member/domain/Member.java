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

// Member.java - ElementCollection 대신 비트마스킹 적용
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

    // 🔽 비트마스킹으로 변경된 필드들
    @Column(name = "languages_mask")
    private Integer languagesMask = 0;

    @Enumerated(EnumType.STRING)
    private LanguageLevel languageLevel;

    @Column(name = "motivations_mask")
    private Integer motivationsMask = 0;

    private String expectedActivity;

    // 프로그래밍 언어 비트마스킹 메서드들
    public List<ProgrammingLanguage> getLanguages() {
        List<ProgrammingLanguage> languages = new ArrayList<>();
        ProgrammingLanguage[] allLanguages = ProgrammingLanguage.values();

        for (int i = 0; i < allLanguages.length; i++) {
            if ((languagesMask & (1 << i)) != 0) {
                languages.add(allLanguages[i]);
            }
        }
        return languages;
    }

    public void setLanguages(List<ProgrammingLanguage> languages) {
        this.languagesMask = 0;
        ProgrammingLanguage[] allLanguages = ProgrammingLanguage.values();

        for (ProgrammingLanguage language : languages) {
            for (int i = 0; i < allLanguages.length; i++) {
                if (allLanguages[i] == language) {
                    this.languagesMask |= (1 << i);
                    break;
                }
            }
        }
    }

    public boolean hasLanguage(ProgrammingLanguage language) {
        ProgrammingLanguage[] allLanguages = ProgrammingLanguage.values();
        for (int i = 0; i < allLanguages.length; i++) {
            if (allLanguages[i] == language) {
                return (languagesMask & (1 << i)) != 0;
            }
        }
        return false;
    }

    // 동기 비트마스킹 메서드들
    public List<Motivation> getMotivations() {
        List<Motivation> motivations = new ArrayList<>();
        Motivation[] allMotivations = Motivation.values();

        for (int i = 0; i < allMotivations.length; i++) {
            if ((motivationsMask & (1 << i)) != 0) {
                motivations.add(allMotivations[i]);
            }
        }
        return motivations;
    }

    public void setMotivations(List<Motivation> motivations) {
        this.motivationsMask = 0;
        Motivation[] allMotivations = Motivation.values();

        for (Motivation motivation : motivations) {
            for (int i = 0; i < allMotivations.length; i++) {
                if (allMotivations[i] == motivation) {
                    this.motivationsMask |= (1 << i);
                    break;
                }
            }
        }
    }

    public boolean hasMotivation(Motivation motivation) {
        Motivation[] allMotivations = Motivation.values();
        for (int i = 0; i < allMotivations.length; i++) {
            if (allMotivations[i] == motivation) {
                return (motivationsMask & (1 << i)) != 0;
            }
        }
        return false;
    }

    // streak 계산 메서드 (기존과 동일)
    public com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse calculateStreakHeatmap() {
        String bitStream = this.getRating().getStreak().getBitStream();

        if (bitStream == null || bitStream.isEmpty()) {
            return new com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse(0, 0, 0, java.util.List.of());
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

        return new com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse(
                totalActiveDays, this.getRating().getStreak().getCurrentStreak(), longestStreak, solvedDates);
    }

    // 기존 생성자 수정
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
            Rating rating,
            List<ProgrammingLanguage> languages,
            LanguageLevel languageLevel,
            List<Motivation> motivations,
            String expectedActivity) {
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
        this.setLanguages(languages != null ? languages : new ArrayList<>());
        this.languageLevel = languageLevel;
        this.setMotivations(motivations != null ? motivations : new ArrayList<>());
        this.expectedActivity = expectedActivity;
    }

    // 기존 메서드들
    public static Member createGuestOf(OAuth2User oAuth2User) {
        return Member.builder()
                .email((String) oAuth2User.getAttributes().get("email"))
                .oauthId(oAuth2User.getName())
                .memberRole(MemberRole.GUEST)
                .adminRole(AdminRole.NONE)
                .isSignupCompleted(false)
                .rating(Rating.createEmptyRating())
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
            List<ProgrammingLanguage> languages,
            LanguageLevel languageLevel,
            List<Motivation> motivations,
            String expectedActivity) {
        this.name = name;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.department = department;
        this.isDoubleMajor = isDoubleMajor;
        this.grade = grade;
        this.absenceStatus = absenceStatus;
        this.bojHandle = bojHandle;
        this.setLanguages(languages);
        this.languageLevel = languageLevel;
        this.setMotivations(motivations);
        this.expectedActivity = expectedActivity;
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
