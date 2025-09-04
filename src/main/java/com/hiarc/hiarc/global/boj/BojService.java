package com.hiarc.hiarc.global.boj;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.global.aws.LambdaService;
import com.hiarc.hiarc.global.boj.dto.BojAssignmentScoreboardDto;
import com.hiarc.hiarc.global.properties.LambdaProperties;
import java.io.IOException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class BojService {

    private final LambdaService lambdaService;
    private final LambdaProperties lambdaProperties;
    private final ObjectMapper objectMapper;

    public BojAssignmentScoreboardDto crawlBojAssignmentScoreboards(String requiredUrl, String practiceUrl) {
        try {
            Map<String, String> payloadMap = Map.of(
                    "requiredUrl", requiredUrl,
                    "practiceUrl", practiceUrl);
            String payloadJson = objectMapper.writeValueAsString(payloadMap);
            String functionName = lambdaProperties.functions().get("scraper");
            JsonNode responseNode = lambdaService.invokeLambda(functionName, payloadJson);

            // Lambda 응답의 "data" 필드를 BojAssignmentScoreboardDto로 변환합니다.
            return objectMapper.treeToValue(responseNode.get("data"), BojAssignmentScoreboardDto.class);

        } catch (IOException e) {
            log.error("Failed to process Lambda response for assignment scoreboards", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        }
    }
}
