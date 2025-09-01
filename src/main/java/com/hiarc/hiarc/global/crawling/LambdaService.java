package com.hiarc.hiarc.global.crawling;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.global.crawling.dto.BojSubmissionDto;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;

@Slf4j
@Service
@RequiredArgsConstructor
public class LambdaService {

    private final LambdaClient lambdaClient;
    private final ObjectMapper objectMapper; // JSON 파싱을 위한 Jackson ObjectMapper
    private final String functionName = "my-boj-crawling-lambda"; // AWS에 생성한 Lambda 함수 이름

    /**
     * BOJ 연습 문제 페이지에서 문제 목록을 크롤링하는 Lambda를 호출합니다.
     * @param practiceUrl 크롤링할 연습 문제 URL
     * @return 문제 번호 리스트
     */
    public List<Integer> crawlBojProblemList(String practiceUrl) {
        try {
            // 1. Lambda에 보낼 Payload 생성
            Map<String, String> payloadMap = Map.of("url", practiceUrl, "type", "problems");
            String payloadJson =
                    objectMapper.writeValueAsString(Map.of("body", objectMapper.writeValueAsString(payloadMap)));

            // 2. Lambda 동기 호출 및 응답 받기
            JsonNode responseNode = invokeLambda(payloadJson);

            // 3. 응답 결과에서 "problem_ids"를 추출하여 반환
            return objectMapper.convertValue(responseNode.get("problem_ids"), new TypeReference<>() {});

        } catch (IOException e) {
            log.error("Failed to process Lambda response for problem list", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        }
    }

    /**
     * BOJ 채점 현황 페이지에서 제출 목록을 크롤링하는 Lambda를 호출합니다.
     * @param statusUrl 크롤링할 채점 현황 URL
     * @return 제출 정보 DTO 리스트
     */
    public List<BojSubmissionDto> crawlBojSubmissions(String statusUrl) {
        try {
            // 1. Lambda에 보낼 Payload 생성
            Map<String, String> payloadMap = Map.of("url", statusUrl, "type", "submissions");
            String payloadJson =
                    objectMapper.writeValueAsString(Map.of("body", objectMapper.writeValueAsString(payloadMap)));

            // 2. Lambda 동기 호출 및 응답 받기
            JsonNode responseNode = invokeLambda(payloadJson);

            // 3. 응답 결과에서 "data"를 추출하여 BojSubmissionDto 리스트로 변환하여 반환
            return objectMapper.convertValue(responseNode.get("data"), new TypeReference<>() {});

        } catch (IOException e) {
            log.error("Failed to process Lambda response for submissions", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        }
    }

    /**
     * Lambda 함수를 동기적으로 호출하고, 그 결과를 JSON 형태로 파싱하여 반환하는 private 메서드
     * @param payloadJson Lambda에 전달할 JSON 형식의 payload 문자열
     * @return Lambda가 반환한 body의 JSON 노드
     */
    private JsonNode invokeLambda(String payloadJson) throws IOException {
        InvokeRequest request = InvokeRequest.builder()
                .functionName(functionName)
                .invocationType(InvocationType.REQUEST_RESPONSE) // 결과를 받아야 하므로 동기 호출
                .payload(SdkBytes.fromUtf8String(payloadJson))
                .build();

        try {
            InvokeResponse response = lambdaClient.invoke(request);
            String responseJson = response.payload().asUtf8String();

            // Lambda 응답의 body만 추출하여 파싱
            JsonNode rootNode = objectMapper.readTree(responseJson);
            String bodyString = rootNode.get("body").asText();

            return objectMapper.readTree(bodyString);

        } catch (Exception e) {
            log.error("Failed to invoke Lambda function: {}", functionName, e);
            throw new RuntimeException("Lambda 함수 호출에 실패했습니다.", e);
        }
    }
}
