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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * solved.ac 계정으로 로그인하는 회원(#196). 테이블은 {@code member_v3}(V16)이다.
 *
 * <p>신원 키는 solved.ac 계정 번호({@code solvedac_user_id})다. 핸들은 바뀔 수 있어 신원 키로 쓰지 않는다. 다른 회원이 옛 핸들을 가져가면 이
 * 행의 핸들을 비우고 그 시각을 {@code handle_stale_at} 에 남긴다. 다음에 로그인하면 새 핸들을 받는다.
 *
 * <p>구 {@code member} 는 {@link LegacyMember} 로 남아 지난 기록 표시에만 쓰이고, 이 엔티티와 이어 붙이지 않는다.
 *
 * <p>유니크 인덱스 두 개({@code ux_member_v3_solvedac_user_id}, {@code ux_member_v3_handle})는 엔티티에 선언하지 않고 V16 이 유일한
 * 생성 지점이다. 핸들 인덱스는 {@code lower(handle)} 표현식 인덱스라 H2 테스트에는 생기지 않는다.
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

    /** 기본 네이밍 전략은 {@code solvedAcUserId} 를 {@code solved_ac_user_id} 로 바꾸므로 컬럼 이름을 적는다. */
    @Column(name = "solvedac_user_id", nullable = false)
    private Long solvedAcUserId;

    @Column(length = 64)
    private String handle;

    /** 핸들이 더는 맞지 않다고 판단한 시각. 다른 회원에게 핸들을 넘겼을 때 기록하고, 다시 로그인해 핸들을 받으면 비운다. */
    private OffsetDateTime handleStaleAt;

    private String name;
    private String email;

    /** 홍익대 이메일 인증 완료 시각. null 이면 가입 신청이 막힌다. */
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

    /**
     * solved.ac 로그인으로 처음 들어온 사람을 게스트 회원으로 만든다. 회원을 만드는 유일한 경로다.
     *
     * <p>solved.ac 는 이메일을 주지 않으므로 {@code email} 은 null 로 남고 홍익대 이메일 인증({@link #verifyEmail(String)})에서
     * 채워진다.
     */
    public static MemberV3 createGuestOf(SolvedAcMemberInfo info) {
        return MemberV3.builder()
                .solvedAcUserId(info.solvedAcUserId())
                .handle(info.handle())
                .memberRole(MemberRole.GUEST)
                .adminRole(AdminRole.NONE)
                .isSignupCompleted(false)
                .build();
    }

    /**
     * solved.ac 가 지금 알려 준 핸들로 맞춘다. 핸들이 다시 확인됐으므로 {@code handle_stale_at} 도 비운다.
     *
     * <p>{@link #releaseHandle(OffsetDateTime)} 와 함께 핸들을 바꾸는 유일한 경로다. 같은 값이면 바뀌는 것이 없어 UPDATE 도 나가지
     * 않는다.
     */
    public void syncHandle(String handle) {
        this.handle = handle;
        this.handleStaleAt = null;
    }

    /** 다른 회원이 이 핸들을 가져갔다. 핸들을 비우고 그 시각을 남긴다. 다음 로그인 때 {@link #syncHandle(String)} 로 새 핸들을 받는다. */
    public void releaseHandle(OffsetDateTime now) {
        this.handle = null;
        this.handleStaleAt = now;
    }

    /**
     * solved.ac 가 이 핸들을 모른다고 답했다. 핸들을 바꾼 것으로 보고 그 시각을 남긴다. 핸들은 비우지 않는다. 다음에 로그인해
     * {@link #syncHandle(String)} 로 새 핸들을 받을 때까지 프로필은 옛 핸들로 보인다.
     *
     * <p>이미 남은 시각이 있으면 처음 관측한 시각을 지킨다.
     */
    public void markHandleStale(OffsetDateTime now) {
        if (handleStaleAt == null) {
            this.handleStaleAt = now;
        }
    }

    /**
     * 핸들을 다시 확인해야 하는 회원인가. 핸들이 낡았다고 관측됐거나 비어 있으면 그렇다. 다음 로그인 전까지 solved.ac 를 이 핸들로 부르지 않는다.
     *
     * <p>이 판정은 여기에만 둔다. 레이팅 갱신 큐 적재처럼 이 판정이 필요한 곳은 이 메서드를 부른다.
     */
    public boolean needsHandleRecheck() {
        return handleStaleAt != null || handle == null || handle.isBlank();
    }

    /** 같은 solved.ac 계정인가. 핸들이 아니라 바뀌지 않는 계정 번호로 본다. */
    public boolean isSameAccount(SolvedAcMemberInfo info) {
        return solvedAcUserId != null && solvedAcUserId == info.solvedAcUserId();
    }

    /**
     * 학회 공식 계정인가. 가입 신청 대상 판정과 학기 시작 강등에서 뺄 때 쓴다.
     *
     * @param officialSolvedAcUserId 설정값({@code hiarc.official-account.solvedac-user-id}). 비어 있으면 공식 계정이 없는 것으로 본다
     */
    public boolean isOfficialAccount(Long officialSolvedAcUserId) {
        return officialSolvedAcUserId != null && officialSolvedAcUserId.equals(solvedAcUserId);
    }

    /** 홍익대 이메일 인증 성공. 이메일과 인증 시각을 함께 기록한다(둘이 어긋나지 않도록 한 메서드로 묶는다). */
    public void verifyEmail(String email) {
        this.email = email;
        this.emailVerifiedAt = LocalDateTime.now();
    }

    public void updateIntroduction(String introduction) {
        this.introduction = introduction;
    }

    /** 가입 신청 때 받은 회원 정보. 핸들은 여기서 바꾸지 않는다. 로그인 때 solved.ac 가 알려 준 값만 {@link #syncHandle(String)} 로 들어온다. */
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

    /** 설문 응답을 갱신한다. 다중 선택(languages, motivations)은 콤마로 구분한 문자열로 저장한다. */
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

    public List<String> getLanguagesList() {
        return splitChoices(languages);
    }

    public List<String> getMotivationsList() {
        return splitChoices(motivations);
    }

    private static String joinChoices(List<String> choices) {
        return choices != null && !choices.isEmpty() ? String.join(", ", choices) : "";
    }

    private static List<String> splitChoices(String joined) {
        if (joined == null || joined.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.stream(joined.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
