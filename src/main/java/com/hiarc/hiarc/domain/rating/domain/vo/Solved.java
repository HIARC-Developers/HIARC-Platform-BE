package com.hiarc.hiarc.domain.rating.domain.vo;

import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.solvedac.dto.ProblemStatsDto;
import com.hiarc.hiarc.global.solvedac.dto.SolvedProblemDto;
import jakarta.persistence.Embeddable;
import java.util.*;
import java.util.stream.Collectors;
import lombok.*;

@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Solved {

    private String solvedData;

    private Integer totalSolved;

    @Builder(access = AccessLevel.PRIVATE)
    private Solved(String solvedData, Integer totalSolved) {
        this.solvedData = solvedData;
        this.totalSolved = totalSolved;
    }

    public static Solved createEmptySolved() {
        return Solved.builder().solvedData("0000".repeat(31)).totalSolved(0).build();
    }

    public static int calculateScoreDiff(Solved oldSolved, Solved newSolved) {
        int totalCountDiff = newSolved.getTotalSolved() - oldSolved.getTotalSolved();
        int scoreDiff = 0;

        List<Tier> tiers =
                Arrays.stream(Tier.values()).sorted(Collections.reverseOrder()).toList();

        // 티어 역순 순회
        for (Tier tier : tiers) {
            int oldSolvedCount = oldSolved.getSolvedCountOf(tier);
            int newSolvedCount = newSolved.getSolvedCountOf(tier);
            int tierCountDiff = newSolvedCount - oldSolvedCount;

            if (tierCountDiff > 0) {
                tierCountDiff = Math.min(tierCountDiff, totalCountDiff);
                totalCountDiff -= tierCountDiff;
                scoreDiff += tier.getTierRating() * tierCountDiff;
                if (totalCountDiff == 0) break;
            }
        }

        return scoreDiff;
    }

    // 학회원 가입 시에 initialized 안되었을 시 호출
    public static Solved createSolved(SolvedProblemDto solvedProblemDto) {
        String solvedData = solvedProblemDto.problemStats().stream()
                .sorted(Comparator.comparing(ProblemStatsDto::level))
                .map(problemStat -> String.format("%04d", problemStat.solved()))
                .collect(Collectors.joining());

        Integer totalSolved = solvedProblemDto.totalSolved();

        return Solved.builder().solvedData(solvedData).totalSolved(totalSolved).build();
    }

    public Integer getSolvedCountOf(Tier tier) {
        int beginIndex = tier.getLevel() * 4;
        return Integer.parseInt(solvedData.substring(beginIndex, beginIndex + 4));
    }
}
