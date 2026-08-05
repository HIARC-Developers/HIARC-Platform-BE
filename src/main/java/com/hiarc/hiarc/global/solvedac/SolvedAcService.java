package com.hiarc.hiarc.global.solvedac;

import com.hiarc.hiarc.global.aws.LambdaService;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.LambdaProperties;
import com.hiarc.hiarc.global.solvedac.dto.SolvedProblemDto;
import com.hiarc.hiarc.global.solvedac.dto.TierDto;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * solved.ac 연동 — 문제 수·티어 조회 전용.
 *
 * <p>홍익대 소속 검증({@code validateHandle})은 제거됐다. 소속 확인은 이제 홍익대 이메일 인증이 담당하며, 그 결과 이 클래스에서 직접
 * {@code RestTemplate} 으로 solved.ac 를 호출하던 경로도 함께 사라졌다 — 남은 두 조회는 모두 Lambda 위임이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SolvedAcService {

    private final LambdaService lambdaService;
    private final LambdaProperties lambdaProperties;
    private final ObjectMapper objectMapper;

    public SolvedProblemDto fetchProblemStats(String handle) {
        try {
            String functionName = lambdaProperties.functions().get("solved-problem-stats");
            String payloadJson = objectMapper.writeValueAsString(Map.of("handle", handle));
            JsonNode responseNode = lambdaService.invokeLambda(functionName, payloadJson);

            return objectMapper.treeToValue(responseNode, SolvedProblemDto.class);

        } catch (JacksonException e) { // 직렬화 실패 (Jackson 3 은 unchecked)
            log.error("Failed to process Lambda response for problem stats", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        } catch (Exception e) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }

    public TierDto fetchTier(String handle) {
        try {
            String functionName = lambdaProperties.functions().get("solved-tier");
            String payloadJson = objectMapper.writeValueAsString(Map.of("handle", handle));
            JsonNode responseNode = lambdaService.invokeLambda(functionName, payloadJson);

            return objectMapper.treeToValue(responseNode, TierDto.class);

        } catch (JacksonException e) { // 직렬화 실패 (Jackson 3 은 unchecked)
            log.error("Failed to process Lambda response for problem stats", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        } catch (Exception e) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }
}
