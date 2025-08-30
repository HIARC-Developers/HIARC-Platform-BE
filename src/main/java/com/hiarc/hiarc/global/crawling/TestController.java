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

    private final BojCrawlingService bojCrawlingService;

    /**
     * BOJ 채점 현황 페이지 URL을 받아 크롤링 결과를 테스트하는 엔드포인트입니다.
     * @param url 테스트할 BOJ 채점 현황 URL
     * @return 크롤링된 제출 목록
     */
    @GetMapping("/test/crawl")
    public ResponseEntity<List<BojSubmissionDto>> testBojCrawling(@RequestParam("url") String url) {
        // URL을 채점 현황(status) URL로 변환하는 로직을 재사용하거나 직접 넣어줍니다.
        String statusUrl = convertToStatusUrl(url);

        // 크롤링 서비스 호출
        List<BojSubmissionDto> submissions = bojCrawlingService.getAssignmentSubmissions(statusUrl);

        // 결과를 JSON 형태로 반환
        return ResponseEntity.ok(submissions);
    }

    // InstructorStudyService에 있던 URL 변환 로직을 그대로 가져옵니다.
    private String convertToStatusUrl(String practiceUrl) {
        // 이미 status URL인 경우 그대로 반환
        if (practiceUrl.contains("/status?")) {
            return practiceUrl;
        }
        // practice/view URL인 경우 변환
        try {
            String[] parts = practiceUrl.split("/");
            String groupId = parts[parts.length - 2];
            String practiceId = parts[parts.length - 1];
            return String.format("https://www.acmicpc.net/status?group_id=%s&practice_id=%s", groupId, practiceId);
        } catch (Exception e) {
            // 간단한 예외 처리
            throw new IllegalArgumentException("유효하지 않은 BOJ 연습 문제 URL 형식입니다: " + practiceUrl);
        }
    }

    /**
     * 명세와 동일한 입력으로 BOJ 과제 통과 여부를 테스트하는 엔드포인트입니다.
     * @param bojHandle          테스트할 학생의 BOJ 핸들
     * @param practiceUrl        연습 문제가 포함된 BOJ 연습 세트 URL
     * @param minPracticeCount   통과에 필요한 최소 연습 문제 개수
     * @return                   과제 채점 결과
     */
    @GetMapping("/test/check-assignment")
    public ResponseEntity<Map<String, Object>> testAssignmentCheck(
            @RequestParam("bojHandle") String bojHandle,
            @RequestParam("requiredUrl") String requiredUrl,
            @RequestParam("practiceUrl") String practiceUrl,
            @RequestParam("minCount") int minPracticeCount) {

        LocalDateTime deadline = LocalDateTime.now();

        // --- 필수 문제 체크 로직 ---
        List<Integer> requiredProblems = bojCrawlingService.getProblemIdsFromPracticeUrl(requiredUrl);
        String requiredStatusUrl = convertToStatusUrl(requiredUrl);
        List<BojSubmissionDto> requiredSubmissions = bojCrawlingService.getAssignmentSubmissions(requiredStatusUrl);
        Set<Integer> solvedRequiredProblems = requiredSubmissions.stream()
                .filter(s -> s.bojHandle().equals(bojHandle) && s.timestamp().isBefore(deadline))
                .map(BojSubmissionDto::problemId)
                .collect(Collectors.toSet());
        boolean allRequiredSolved = solvedRequiredProblems.containsAll(requiredProblems);
        Map<Integer, Boolean> requiredProblemsStatus = new LinkedHashMap<>();
        requiredProblems.forEach(p -> requiredProblemsStatus.put(p, solvedRequiredProblems.contains(p)));

        // --- 연습 문제 체크 로직 ---
        String practiceStatusUrl = convertToStatusUrl(practiceUrl);
        List<BojSubmissionDto> practiceSubmissions = bojCrawlingService.getAssignmentSubmissions(practiceStatusUrl);

        // [수정] 푼 연습 문제 목록을 Set으로 저장합니다.
        Set<Integer> solvedPracticeProblems = practiceSubmissions.stream()
                .filter(s -> s.bojHandle().equals(bojHandle) && s.timestamp().isBefore(deadline))
                .map(BojSubmissionDto::problemId)
                .collect(Collectors.toSet());

        // [수정] Set의 크기로 푼 문제 수를 계산합니다.
        long solvedPracticeCount = solvedPracticeProblems.size();
        boolean practiceConditionSatisfied = solvedPracticeCount >= minPracticeCount;

        // --- 최종 결과 조합 ---
        boolean isTaskDone = allRequiredSolved && practiceConditionSatisfied;

        // [추가] 필수와 연습에서 푼 모든 문제 목록을 합칩니다. (Set을 사용해 중복 제거)
        Set<Integer> totalSolvedProblems = new HashSet<>(solvedRequiredProblems);
        totalSolvedProblems.addAll(solvedPracticeProblems);

        // 6. 결과를 Map 형태로 만들어 반환
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("bojHandle", bojHandle);
        response.put("isTaskDone", isTaskDone);
        response.put("allRequiredProblemsSolved", allRequiredSolved);
        response.put("practiceProblemsConditionSatisfied", practiceConditionSatisfied);
        response.put("requiredProblemsStatus", requiredProblemsStatus);
        response.put("solvedPracticeProblemCount", (int) solvedPracticeCount);
        response.put("minPracticeProblemCount", minPracticeCount);
        response.put("totalSolvedProblems", totalSolvedProblems); // [수정] 새로 만든 변수를 사용합니다.

        return ResponseEntity.ok(response);
    }
}
