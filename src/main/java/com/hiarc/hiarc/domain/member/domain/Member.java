package com.hiarc.hiarc.domain.member.domain;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.*;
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

    // 🔽 String으로 변경된 설문조사 필드들
    @Column(name = "languages", length = 500)
    private String languages; // 다중 선택 - 컴마로 구분된 문자열

    @Column(name = "language_level", length = 100)
    private String languageLevel; // 단일 선택 - 단순 문자열

    @Column(name = "motivations", length = 500)
    private String motivations; // 다중 선택 - 컴마로 구분된 문자열

    @Column(name = "expected_activity", length = 500)
    private String expectedActivity; // 단일 응답 - 단순 문자열

    // 프로그래밍 언어 관련 메서드들
    public List<String> getLanguagesList() {
        if (languages == null || languages.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.stream(languages.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private void setLanguagesList(List<String> languagesList) {
        this.languages = languagesList != null && !languagesList.isEmpty() ? String.join(", ", languagesList) : "";
    }

    public boolean hasLanguage(String language) {
        return getLanguagesList().contains(language);
    }

    // 동기 관련 메서드들
    public List<String> getMotivationsList() {
        if (motivations == null || motivations.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.stream(motivations.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private void setMotivationsList(List<String> motivationsList) {
        this.motivations =
                motivationsList != null && !motivationsList.isEmpty() ? String.join(", ", motivationsList) : "";
    }

    public boolean hasMotivation(String motivation) {
        return getMotivationsList().contains(motivation);
    }

    // 수정된 생성자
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
            List<String> languagesList,
            String languageLevel,
            List<String> motivationsList,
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
        this.setLanguagesList(languagesList);
        this.languageLevel = languageLevel;
        this.setMotivationsList(motivationsList);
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
            List<String> languagesList, // 다중 선택 리스트
            String languageLevel, // 단일 선택 문자열
            List<String> motivationsList, // 다중 선택 리스트
            String expectedActivity) { // 단일 응답 문자열

        this.name = name;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.department = department;
        this.isDoubleMajor = isDoubleMajor;
        this.grade = grade;
        this.absenceStatus = absenceStatus;
        this.bojHandle = bojHandle;
        updateSurvey(languagesList, languageLevel, motivationsList, expectedActivity);
    }

    /** 설문 응답을 갱신한다 — 다중 선택(languages/motivations)은 콤마 구분 문자열로 저장된다. */
    public void updateSurvey(
            List<String> languagesList, String languageLevel, List<String> motivationsList, String expectedActivity) {
        setLanguagesList(languagesList);
        this.languageLevel = languageLevel;
        setMotivationsList(motivationsList);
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

    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SemesterMember> semesterMembers = new ArrayList<>();
}
