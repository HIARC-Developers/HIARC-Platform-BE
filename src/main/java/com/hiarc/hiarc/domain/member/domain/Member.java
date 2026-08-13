package com.hiarc.hiarc.domain.member.domain;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.security.oauth2.OidcMemberInfo;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    private String linearSolveHandle;
    private String name;
    private String email;
    private String phoneAddress;
    private String studentId;

    @Enumerated(EnumType.STRING)
    private Grade grade;

    private String oauthId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private OauthProvider oauthProvider;

    /** 홍익대 이메일 인증 완료 시각. null 이면 signup 이 차단된다. */
    private LocalDateTime emailVerifiedAt;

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

    /**
     * 레이팅 v2 역참조. FK({@code rating_v2.member_id})는 {@link RatingV2} 가 소유한다.
     *
     * <p><b>왜 역참조를 두는가.</b> 이것이 없으면 랭킹 쿼리가 {@code ratingV2.member.eq(member)} 같은 ON 절로 두 루트를 엮어야
     * 한다. 매핑을 두면 {@code member.ratingV2} 경로 조인이 되어 조건이 사라지고, 구 구조에서 10개 빌더에 흩어져 있던
     * {@code member.rating.eq(rating)} theta join 이 전부 정리된다.
     *
     * <p><b>주의 — 역방향 1:1 은 지연 로딩이 되지 않는다.</b> Hibernate 는 바이트코드 강화 없이는 "연관이 null 인지" 를 알 수 없어
     * {@code FetchType.LAZY} 를 붙여도 {@link Member} 를 읽을 때마다 함께 조회한다. 소유 측인 {@code rating} 과 달리 피할 수 없는
     * 비용이며, 대신 <b>레이팅 조회에 별도 왕복이 필요 없어지는</b> 이득과 맞바꾼다.
     *
     * <p>이 필드로 값을 바꾸지 않는다. 생성·저장은 {@code RatingV2Repository} 를 통한다.
     */
    @OneToOne(mappedBy = "member", fetch = FetchType.LAZY)
    private RatingV2 ratingV2;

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
            String linearSolveHandle,
            String name,
            String email,
            String phoneAddress,
            String studentId,
            Grade grade,
            String oauthId,
            OauthProvider oauthProvider,
            LocalDateTime emailVerifiedAt,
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
        this.linearSolveHandle = linearSolveHandle;
        this.name = name;
        this.email = email;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.grade = grade;
        this.oauthId = oauthId;
        this.oauthProvider = oauthProvider;
        this.emailVerifiedAt = emailVerifiedAt;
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

    /**
     * OIDC 로그인으로 확보한 신원으로 게스트 회원을 만든다.
     *
     * <p>LinearSolve 는 이메일 클레임을 주지 않으므로 {@code email} 은 null 로 남고, 홍익대 이메일 인증 성공 시 {@link
     * #verifyEmail(String)} 로 채워진다. 핸들은 사용자 입력이 아니라 provider 클레임에서 온다.
     */
    public static Member createGuestOf(OidcMemberInfo oidcMemberInfo) {
        return Member.builder()
                .oauthId(oidcMemberInfo.sub())
                .oauthProvider(OauthProvider.LINEARSOLVE)
                .linearSolveHandle(oidcMemberInfo.handle())
                .memberRole(MemberRole.GUEST)
                .adminRole(AdminRole.NONE)
                .isSignupCompleted(false)
                .rating(Rating.createEmptyRating())
                .build();
    }

    /** 홍익대 이메일 인증 성공 — 이메일과 인증 시각을 함께 기록한다(둘이 어긋나지 않도록 한 메서드로 묶는다). */
    public void verifyEmail(String email) {
        this.email = email;
        this.emailVerifiedAt = LocalDateTime.now();
    }

    /** 레거시 Google 계정을 LinearSolve 신원으로 이관한다. 호출부(MemberService)에서 1회로 제한하고 감사 로그를 남긴다. */
    public void rebindToLinearSolve(String sub) {
        this.oauthId = sub;
        this.oauthProvider = OauthProvider.LINEARSOLVE;
    }

    /** provider 가 내려준 정규화 핸들로 동기화한다. */
    public void syncLinearSolveHandle(String handle) {
        this.linearSolveHandle = handle;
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
        // linearSolveHandle 은 여기서 손대지 않는다 — 로그인 시점에 provider handle 로 확정되며 syncLinearSolveHandle 만이 갱신 경로다.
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
