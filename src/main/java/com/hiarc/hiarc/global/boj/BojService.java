package com.hiarc.hiarc.global.boj;

import com.hiarc.hiarc.global.aws.LambdaService;
import com.hiarc.hiarc.global.boj.dto.BojAssignmentScoreboardDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.LambdaProperties;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class BojService {

    private final LambdaService lambdaService;
    private final LambdaProperties lambdaProperties;
    private final ObjectMapper objectMapper;

    public BojAssignmentScoreboardDto scrapeBojAssignmentScoreboards(String requiredUrl, String practiceUrl) {
        int maxAttempts = 5; // 최대 5회까지 재시도
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String functionName = lambdaProperties.functions().get("scraper");
                String payloadJson =
                        objectMapper.writeValueAsString(Map.of("requiredUrl", requiredUrl, "practiceUrl", practiceUrl));
                JsonNode responseNode = lambdaService.invokeLambda(functionName, payloadJson);

                // Lambda 응답의 "data" 필드를 BojAssignmentScoreboardDto로 변환합니다.
                return objectMapper.treeToValue(responseNode.get("data"), BojAssignmentScoreboardDto.class);

            } catch (JacksonException e) { // 직렬화 실패 (Jackson 3 은 unchecked)
                log.error("Failed to process Lambda response for assignment scoreboards", e);
                throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
            } catch (Exception e) {
                // 왜 실패했는지 로깅
                if (attempt == maxAttempts) {
                    throw new GeneralException(ErrorStatus.BAD_REQUEST);
                }
            }
        }
        throw new GeneralException(ErrorStatus.BAD_REQUEST);
    }
}
