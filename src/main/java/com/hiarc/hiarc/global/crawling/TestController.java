package com.hiarc.hiarc.global.crawling; // 본인 프로젝트의 컨트롤러 패키지 경로에 맞게 수정하세요.

import com.hiarc.hiarc.global.crawling.dto.BojSubmissionDto;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Profile("local") // local 프로필에서만 이 컨트롤러가 활성화됩니다.
@RestController
@RequiredArgsConstructor
public class TestController {

    // [수정] BojCrawlingService 대신 LambdaService를 사용합니다.
    private final LambdaService lambdaService;

    /**
     * BOJ 채점 현황 페이지 URL을 받아 크롤링 결과를 테스트하는 엔드포인트입니다.
     * @param url 테스트할 BOJ 연습 문제 또는 채점 현황 URL
     * @return 크롤링된 제출 목록
     */
    @GetMapping("/test/crawl")
    public ResponseEntity<List<BojSubmissionDto>> testBojCrawling(@RequestParam("url") String url) {
        String statusUrl = convertToStatusUrl(url);

        // [수정] LambdaService의 메서드를 호출합니다.
        List<BojSubmissionDto> submissions = lambdaService.crawlBojSubmissions(statusUrl);

        return ResponseEntity.ok(submissions);
    }

    // URL 변환 로직은 그대로 유지합니다.
    private String convertToStatusUrl(String practiceUrl) {
        if (practiceUrl.contains("/status?")) {
            return practiceUrl;
        }
        try {
            String[] parts = practiceUrl.split("/");
            String groupId = parts[parts.length - 2];
            String practiceId = parts[parts.length - 1];
            return String.format("https://www.acmicpc.net/status?group_id=%s&practice_id=%s", groupId, practiceId);
        } catch (Exception e) {
            throw new IllegalArgumentException("유효하지 않은 BOJ 연습 문제 URL 형식입니다: " + practiceUrl);
        }
    }

    /**
     * 명세와 동일한 입력으로 BOJ 과제 통과 여부를 테스트하는 엔드포인트입니다.
     */
    @GetMapping("/test/check-assignment")
    public ResponseEntity<Map<String, Object>> testAssignmentCheck(
            @RequestParam("bojHandle") String bojHandle,
            @RequestParam("requiredUrl") String requiredUrl,
            @RequestParam("practiceUrl") String practiceUrl,
            @RequestParam("minCount") int minPracticeCount) {

        LocalDateTime deadline = LocalDateTime.now();

        // [수정] LambdaService의 메서드를 호출하여 크롤링 결과를 가져옵니다.
        // --- 필수 문제 체크 로직 ---
        List<Integer> requiredProblems = lambdaService.crawlBojProblemList(requiredUrl);
        String requiredStatusUrl = convertToStatusUrl(requiredUrl);
        List<BojSubmissionDto> requiredSubmissions = lambdaService.crawlBojSubmissions(requiredStatusUrl);

        // --- 연습 문제 체크 로직 ---
        String practiceStatusUrl = convertToStatusUrl(practiceUrl);
        List<BojSubmissionDto> practiceSubmissions = lambdaService.crawlBojSubmissions(practiceStatusUrl);

        // --- 크롤링 결과를 가공하는 나머지 로직은 모두 동일하게 유지 ---
        Set<Integer> solvedRequiredProblems = requiredSubmissions.stream()
                .filter(s -> s.bojHandle().equals(bojHandle) && s.timestamp().isBefore(deadline))
                .map(BojSubmissionDto::problemId)
                .collect(Collectors.toSet());
        boolean allRequiredSolved = solvedRequiredProblems.containsAll(requiredProblems);
        Map<Integer, Boolean> requiredProblemsStatus = new LinkedHashMap<>();
        requiredProblems.forEach(p -> requiredProblemsStatus.put(p, solvedRequiredProblems.contains(p)));

        Set<Integer> solvedPracticeProblems = practiceSubmissions.stream()
                .filter(s -> s.bojHandle().equals(bojHandle) && s.timestamp().isBefore(deadline))
                .map(BojSubmissionDto::problemId)
                .collect(Collectors.toSet());

        long solvedPracticeCount = solvedPracticeProblems.size();
        boolean practiceConditionSatisfied = solvedPracticeCount >= minPracticeCount;

        boolean isTaskDone = allRequiredSolved && practiceConditionSatisfied;

        Set<Integer> totalSolvedProblems = new HashSet<>(solvedRequiredProblems);
        totalSolvedProblems.addAll(solvedPracticeProblems);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("bojHandle", bojHandle);
        response.put("isTaskDone", isTaskDone);
        response.put("allRequiredProblemsSolved", allRequiredSolved);
        response.put("practiceProblemsConditionSatisfied", practiceConditionSatisfied);
        response.put("requiredProblemsStatus", requiredProblemsStatus);
        response.put("solvedPracticeProblemCount", (int) solvedPracticeCount);
        response.put("minPracticeProblemCount", minPracticeCount);
        response.put("totalSolvedProblems", totalSolvedProblems);

        return ResponseEntity.ok(response);
    }
}
