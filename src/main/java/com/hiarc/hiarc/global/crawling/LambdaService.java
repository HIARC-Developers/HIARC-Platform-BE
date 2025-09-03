package com.hiarc.hiarc.global.crawling;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.global.crawling.dto.BojAssignmentScoreboardDto;
import java.io.IOException;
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
    private final ObjectMapper objectMapper;
    private final String functionName = "my-boj-crawling-lambda";

    private JsonNode invokeLambda(String payloadJson) throws IOException {
        // AWS API Gateway 프록시 통합을 사용하는 경우, event.body는 문자열화된 JSON입니다.
        // Lambda 함수가 이 구조를 예상하도록 body로 감싸줍니다.
        String finalPayload = objectMapper.writeValueAsString(Map.of("body", payloadJson));

        InvokeRequest request = InvokeRequest.builder()
                .functionName(functionName)
                .invocationType(InvocationType.REQUEST_RESPONSE)
                .payload(SdkBytes.fromUtf8String(finalPayload))
                .build();
        try {
            InvokeResponse response = lambdaClient.invoke(request);
            String responseJson = response.payload().asUtf8String();

            JsonNode rootNode = objectMapper.readTree(responseJson);

            // Lambda가 에러를 반환했는지 확인
            if (rootNode.has("errorMessage")) {
                log.error(
                        "Lambda function error: {}",
                        rootNode.get("errorMessage").asText());
                throw new RuntimeException("Lambda 함수 실행 중 오류가 발생했습니다.");
            }

            String bodyString = rootNode.get("body").asText();
            return objectMapper.readTree(bodyString);

        } catch (Exception e) {
            log.error("Failed to invoke Lambda function: {}", functionName, e);
            throw new RuntimeException("Lambda 함수 호출에 실패했습니다.", e);
        }
    }

    public BojAssignmentScoreboardDto crawlBojAssignmentScoreboards(String requiredUrl, String practiceUrl) {
        try {
            Map<String, String> payloadMap = Map.of(
                    "requiredUrl", requiredUrl,
                    "practiceUrl", practiceUrl);
            String payloadJson = objectMapper.writeValueAsString(payloadMap);
            JsonNode responseNode = invokeLambda(payloadJson);

            // Lambda 응답의 "data" 필드를 BojAssignmentScoreboardDto로 변환합니다.
            return objectMapper.treeToValue(responseNode.get("data"), BojAssignmentScoreboardDto.class);

        } catch (IOException e) {
            log.error("Failed to process Lambda response for assignment scoreboards", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        }
    }
}
