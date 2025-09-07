package com.hiarc.hiarc.global.solvedac;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.global.aws.LambdaService;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.LambdaProperties;
import com.hiarc.hiarc.global.solvedac.dto.ProblemStatsDto;
import com.hiarc.hiarc.global.solvedac.dto.response.OrganizationResponse;
import com.hiarc.hiarc.global.solvedac.dto.response.TierResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
public class SolvedAcService {

    private final LambdaService lambdaService;
    private final LambdaProperties lambdaProperties;
    private final ObjectMapper objectMapper;

    public void validateHandle(String handle) {
        String requestUrl = "https://solved.ac/api/v3/user/organizations?handle=" + handle;
        RestTemplate restTemplate = new RestTemplate();

        ResponseEntity<List<OrganizationResponse>> response = restTemplate.exchange(
                requestUrl, HttpMethod.GET, null, new ParameterizedTypeReference<List<OrganizationResponse>>() {});

        List<OrganizationResponse> organizations = response.getBody();

        if (organizations == null || organizations.isEmpty()) {
            throw new GeneralException(ErrorStatus.BOJ_USER_HAS_NO_ORGANIZATION);
        }

        boolean exists = organizations.stream().anyMatch(org -> "홍익대학교".equals(org.name()));

        if (!exists) {
            throw new GeneralException(ErrorStatus.BOJ_USER_HAS_NO_ORGANIZATION);
        }
    }

    public List<ProblemStatsDto> fetchProblemStats(String handle) {
        try {
            String functionName = lambdaProperties.functions().get("");
            String payloadJson = objectMapper.writeValueAsString(Map.of("handle", handle));
            JsonNode responseNode = lambdaService.invokeLambda(functionName, payloadJson);

            return objectMapper.readValue(
                    responseNode.get("body").traverse(), new TypeReference<List<ProblemStatsDto>>() {});

        } catch (IOException e) { // 직렬화 실패
            log.error("Failed to process Lambda response for problem stats", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        } catch (Exception e) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }

    public TierResponse fetchTier(String handle) {
        try {
            String functionName = lambdaProperties.functions().get("");
            String payloadJson = objectMapper.writeValueAsString(Map.of("handle", handle));
            JsonNode responseNode = lambdaService.invokeLambda(functionName, payloadJson);

            return objectMapper.treeToValue(responseNode.get("body"), TierResponse.class);

        } catch (IOException e) { // 직렬화 실패
            log.error("Failed to process Lambda response for problem stats", e);
            throw new RuntimeException("Lambda 응답 처리 중 오류가 발생했습니다.", e);
        } catch (Exception e) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }
}
