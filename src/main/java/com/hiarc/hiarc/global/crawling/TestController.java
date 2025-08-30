package com.hiarc.hiarc.global.crawling; // 본인 프로젝트의 컨트롤러 패키지 경로에 맞게 수정하세요.

import com.hiarc.hiarc.global.crawling.dto.BojSubmissionDto;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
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
     * @param requiredProblemsStr 필수 문제 번호 목록 (쉼표로 구분, 예: "1001,1002")
     * @param practiceUrl        연습 문제가 포함된 BOJ 연습 세트 URL
     * @param minPracticeCount   통과에 필요한 최소 연습 문제 개수
     * @return                   과제 채점 결과
     */
    @GetMapping("/test/check-assignment")
    public ResponseEntity<Map<String, Object>> testAssignmentCheck(
            @RequestParam("bojHandle") String bojHandle,
            @RequestParam("requiredProblems") String requiredProblemsStr,
            @RequestParam("practiceUrl") String practiceUrl,
            @RequestParam("minCount") int minPracticeCount) {

        // 1. 크롤링 실행
        String statusUrl = convertToStatusUrl(practiceUrl);
        List<BojSubmissionDto> allSubmissions = bojCrawlingService.getAssignmentSubmissions(statusUrl);

        // 2. 해당 학생의 '맞은' 제출만 필터링 (테스트용이므로 마감 기한은 현재 시간으로 설정)
        LocalDateTime deadline = LocalDateTime.now();
        List<Integer> solvedProblems = allSubmissions.stream()
                .filter(s -> s.bojHandle().equals(bojHandle))
                .filter(s -> s.timestamp().isBefore(deadline))
                .map(BojSubmissionDto::problemId)
                .distinct()
                .toList();

        List<Integer> requiredProblems;
        // [수정] requiredProblemsStr가 URL 형식인지 확인
        if (requiredProblemsStr.startsWith("http")) {
            // URL이라면 크롤링해서 문제 번호 목록을 가져옴
            requiredProblems = bojCrawlingService.getProblemIdsFromPracticeUrl(requiredProblemsStr);
        } else {
            // 기존 방식대로 쉼표로 구분된 문자열로 처리
            requiredProblems = Stream.of(requiredProblemsStr.split(","))
                    .map(String::trim)
                    .map(Integer::parseInt)
                    .toList();
        }

        Map<Integer, Boolean> requiredProblemsStatus = new LinkedHashMap<>();
        boolean allRequiredSolved = true;
        for (Integer problem : requiredProblems) {
            boolean isSolved = solvedProblems.contains(problem);
            requiredProblemsStatus.put(problem, isSolved);
            if (!isSolved) {
                allRequiredSolved = false;
            }
        }

        // 4. 연습 문제 해결 개수 체크
        long solvedPracticeCount = solvedProblems.stream()
                .filter(p -> !requiredProblems.contains(p))
                .count();

        boolean practiceConditionSatisfied = solvedPracticeCount >= minPracticeCount;

        // 5. 최종 결과 조합
        boolean isTaskDone = allRequiredSolved && practiceConditionSatisfied;

        // 6. 결과를 Map 형태로 만들어 반환
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("bojHandle", bojHandle);
        response.put("isTaskDone", isTaskDone);
        response.put("allRequiredProblemsSolved", allRequiredSolved);
        response.put("practiceProblemsConditionSatisfied", practiceConditionSatisfied);
        response.put("requiredProblemsStatus", requiredProblemsStatus);
        response.put("solvedPracticeProblemCount", solvedPracticeCount);
        response.put("minPracticeProblemCount", minPracticeCount);
        response.put("totalSolvedProblems", solvedProblems);

        return ResponseEntity.ok(response);
    }
}
