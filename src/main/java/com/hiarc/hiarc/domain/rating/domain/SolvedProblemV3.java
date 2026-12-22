package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 회원별 풀이 원장. 한 문제에 한 행이며, 새 행을 넣을 때만 점수를 더해 중복 반영을 방지. 유니크 키
 * {@code (member_v3_id, problem_id, sub_id)}(V19)는 마지막 방어선이고, 반영 전에 원장을 먼저 읽어 거르는 것이 원칙
 */
@Getter
@Entity
@Table(name = "solved_problem_v3")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SolvedProblemV3 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "solved_problem_v3_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_v3_id", nullable = false)
    private MemberV3 member;

    @Column(nullable = false)
    private Integer problemId;

    @Column(nullable = false, length = 16)
    private String subId;

    private Integer bojProblemId;

    /** 반영할 때의 문제 난이도. Integer 는 integer 컬럼을 기대하므로 {@code smallint} 에 맞춰 JDBC 타입 지정 */
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(nullable = false)
    private Integer levelAtSolve;

    @Column(nullable = false)
    private Boolean givesNoRating;

    @Column(nullable = false)
    private OffsetDateTime solvedAt;

    @Column(nullable = false)
    private Long feedEventId;

    /** 이 풀이로 더한 점수. 이벤트 배율을 곱한 값이며 이후 변경하지 않음 */
    @Column(nullable = false)
    private Integer points;

    /** 같은 문제의 {@code unsolved} 이벤트 시각. 점수는 빼지 않고 원장 표시에만 쓰며, 다시 풀면 비움 */
    private OffsetDateTime unsolvedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private SolvedProblemV3(
            MemberV3 member,
            Integer problemId,
            String subId,
            Integer bojProblemId,
            Integer levelAtSolve,
            Boolean givesNoRating,
            OffsetDateTime solvedAt,
            Long feedEventId,
            Integer points) {
        this.member = member;
        this.problemId = problemId;
        this.subId = subId;
        this.bojProblemId = bojProblemId;
        this.levelAtSolve = levelAtSolve;
        this.givesNoRating = givesNoRating;
        this.solvedAt = solvedAt;
        this.feedEventId = feedEventId;
        this.points = points;
    }

    /** {@code points} 는 호출자가 이벤트 배율까지 계산한 값 */
    public static SolvedProblemV3 record(MemberV3 member, SolvedActivity solved, int points) {
        if (solved.kind() != SolvedActivity.Kind.SOLVED) {
            throw new IllegalArgumentException("원장 행은 solved 이벤트로만 만든다: " + solved.kind());
        }
        return SolvedProblemV3.builder()
                .member(member)
                .problemId(solved.problemId())
                .subId(solved.subId())
                .bojProblemId(solved.bojProblemId())
                .levelAtSolve(solved.level())
                .givesNoRating(solved.givesNoRating())
                .solvedAt(solved.occurredAt())
                .feedEventId(solved.eventId())
                .points(points)
                .build();
    }

    public SolvedProblemKey problemKey() {
        return new SolvedProblemKey(problemId, subId);
    }

    /**
     * 재채점 등으로 풀이가 취소되면 시각만 남기고 점수는 빼지 않음.
     * 순서가 어긋난 이벤트가 표시를 뒤집지 않도록, 원장의 풀이보다 앞선 취소는 무시
     */
    public void markUnsolved(OffsetDateTime unsolvedAt) {
        if (unsolvedAt.isBefore(solvedAt)) {
            return;
        }
        this.unsolvedAt = unsolvedAt;
    }

    /** 취소됐던 문제를 다시 푼 경우. 점수는 처음 넣을 때 더했으므로 표시만 제거. 취소보다 앞선 풀이는 무시 */
    public void markSolvedAgain(OffsetDateTime solvedAgainAt) {
        if (unsolvedAt == null || solvedAgainAt.isBefore(unsolvedAt)) {
            return;
        }
        this.unsolvedAt = null;
    }
}
