package com.hiarc.hiarc.domain.member.domain;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 신원 키는 solved.ac 계정 번호이며, 핸들은 바뀔 수 있어 신원 키로 쓰지 않음. 구 회원({@link LegacyMember})과는 연결하지 않음.
 * 계정 번호·핸들의 유니크 인덱스는 엔티티에 선언하지 않고 V16 에서만 생성하므로 H2 테스트에서는 강제되지 않음
 */
@Getter
@Entity
@Table(name = "member_v3")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberV3 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_v3_id")
    private Long id;

    /** 기본 네이밍 전략으로는 {@code solved_ac_user_id} 가 되므로 컬럼 이름 명시 */
    @Column(name = "solvedac_user_id", nullable = false)
    private Long solvedAcUserId;

    @Column(length = 64)
    private String handle;

    /** 핸들이 더는 맞지 않다고 판단한 시각. 다른 회원에게 핸들을 넘겼을 때 기록하고, 다시 로그인해 핸들을 받으면 비운다. */
    private OffsetDateTime handleStaleAt;

    private String name;
    private String email;

    /** 홍익대 이메일 인증 완료 시각. null 이면 가입 신청 차단 */
    private LocalDateTime emailVerifiedAt;

    private String phoneAddress;
    private String studentId;

    @Enumerated(EnumType.STRING)
    private Grade grade;

    private String department;
    private Boolean isDoubleMajor;

    @Enumerated(EnumType.STRING)
    private AbsenceStatus absenceStatus;

    private String introduction;

    @Column(name = "languages", length = 500)
    private String languages; // 다중 선택, 콤마로 구분한 문자열

    @Column(name = "language_level", length = 100)
    private String languageLevel;

    @Column(name = "motivations", length = 500)
    private String motivations; // 다중 선택, 콤마로 구분한 문자열

    @Column(name = "expected_activity", length = 500)
    private String expectedActivity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MemberRole memberRole;

    @Enumerated(EnumType.STRING)
    private AdminRole adminRole;

    @Column(nullable = false)
    private Boolean isSignupCompleted;

    @Builder(access = AccessLevel.PRIVATE)
    private MemberV3(
            Long solvedAcUserId, String handle, MemberRole memberRole, AdminRole adminRole, Boolean isSignupCompleted) {
        this.solvedAcUserId = solvedAcUserId;
        this.handle = handle;
        this.memberRole = memberRole;
        this.adminRole = adminRole;
        this.isSignupCompleted = isSignupCompleted;
    }

    /** 회원을 만드는 유일한 경로. solved.ac 는 이메일을 주지 않으므로 {@code email} 은 {@link #verifyEmail(String)} 전까지 null */
    public static MemberV3 createGuestOf(SolvedAcMemberInfo info) {
        return MemberV3.builder()
                .solvedAcUserId(info.solvedAcUserId())
                .handle(info.handle())
                .memberRole(MemberRole.GUEST)
                .adminRole(AdminRole.NONE)
                .isSignupCompleted(false)
                .build();
    }

    /** solved.ac 가 알려 준 현재 핸들로 갱신. 핸들을 바꾸는 경로는 이 메서드와 {@link #releaseHandle(OffsetDateTime)} 뿐 */
    public void syncHandle(String handle) {
        this.handle = handle;
        this.handleStaleAt = null;
    }

    /** 다른 회원이 이 핸들을 가져간 경우의 처리. 새 핸들은 다음 로그인 때 {@link #syncHandle(String)} 로 갱신 */
    public void releaseHandle(OffsetDateTime now) {
        this.handle = null;
        this.handleStaleAt = now;
    }

    /**
     * solved.ac 가 이 핸들을 모른다고 답한 경우의 처리. 핸들은 비우지 않으므로 다음 로그인 전까지 프로필에는 옛 핸들 표시.
     * 이미 남은 시각이 있으면 처음 관측한 시각을 유지
     */
    public void markHandleStale(OffsetDateTime now) {
        if (handleStaleAt == null) {
            this.handleStaleAt = now;
        }
    }

    /** true 이면 다음 로그인 전까지 이 핸들로 solved.ac 호출 금지. 레이팅 갱신 큐 적재 등 필요한 곳은 모두 이 메서드로 판정 */
    public boolean needsHandleRecheck() {
        return handleStaleAt != null || handle == null || handle.isBlank();
    }

    /** 핸들이 아니라 바뀌지 않는 solved.ac 계정 번호로 판정 */
    public boolean isSameAccount(SolvedAcMemberInfo info) {
        return solvedAcUserId != null && solvedAcUserId == info.solvedAcUserId();
    }

    /**
     * 가입 신청 대상과 학기 시작 강등에서 제외할 학회 공식 계정 판정
     *
     * @param officialSolvedAcUserId 설정값({@code hiarc.official-account.solvedac-user-id}). null 이면 공식 계정이 없는 것으로 처리
     */
    public boolean isOfficialAccount(Long officialSolvedAcUserId) {
        return officialSolvedAcUserId != null && officialSolvedAcUserId.equals(solvedAcUserId);
    }

    /** 이메일과 인증 시각이 어긋나지 않도록 한 메서드에서 함께 기록 */
    public void verifyEmail(String email) {
        this.email = email;
        this.emailVerifiedAt = LocalDateTime.now();
    }

    public void updateIntroduction(String introduction) {
        this.introduction = introduction;
    }

    /** 가입 신청 때 받은 회원 정보 반영. 핸들은 solved.ac 로그인 때 {@link #syncHandle(String)} 로만 받으므로 여기서는 제외 */
    public void updateMemberInfo(
            String name,
            String phoneAddress,
            String studentId,
            String department,
            Boolean isDoubleMajor,
            Grade grade,
            AbsenceStatus absenceStatus,
            List<String> languagesList,
            String languageLevel,
            List<String> motivationsList,
            String expectedActivity) {
        this.name = name;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.department = department;
        this.isDoubleMajor = isDoubleMajor;
        this.grade = grade;
        this.absenceStatus = absenceStatus;
        updateSurvey(languagesList, languageLevel, motivationsList, expectedActivity);
    }

    public void updateSurvey(
            List<String> languagesList, String languageLevel, List<String> motivationsList, String expectedActivity) {
        this.languages = joinChoices(languagesList);
        this.languageLevel = languageLevel;
        this.motivations = joinChoices(motivationsList);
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

    private static String joinChoices(List<String> choices) {
        return choices != null && !choices.isEmpty() ? String.join(", ", choices) : "";
    }
}
