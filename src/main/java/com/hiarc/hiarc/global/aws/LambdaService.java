package com.hiarc.hiarc.global.aws;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class LambdaService {

    private final LambdaClient lambdaClient;
    private final ObjectMapper objectMapper;

    public JsonNode invokeLambda(String functionName, String payloadJson) {
        InvokeRequest request = InvokeRequest.builder()
                .functionName(functionName)
                .invocationType(InvocationType.REQUEST_RESPONSE)
                .payload(SdkBytes.fromUtf8String(payloadJson))
                .build();
        try {
            InvokeResponse response = lambdaClient.invoke(request);
            String responseJson = response.payload().asUtf8String();

            JsonNode rootNode = objectMapper.readTree(responseJson);

            // Lambda가 에러를 반환했는지 확인
            if (rootNode.has("errorMessage")) {
                log.error(
                        "Lambda function error: {}",
                        rootNode.get("errorMessage").asString());
                throw new RuntimeException("Lambda 함수 실행 중 오류가 발생했습니다.");
            }

            if (rootNode.get("statusCode").asInt() != 200) {
                throw new RuntimeException("람다 함수 실패");
            }

            String bodyString = rootNode.get("body").asString();
            return objectMapper.readTree(bodyString);

        } catch (JacksonException e) {
            // Jackson 3 의 파싱 예외는 unchecked(JacksonException extends RuntimeException) 다.
            // Jackson 2 시절 IOException 을 잡던 자리를 그대로 대체한다.
            throw new GeneralException(ErrorStatus.BAD_REQUEST); // 역직렬화 실패
        }
    }
}
