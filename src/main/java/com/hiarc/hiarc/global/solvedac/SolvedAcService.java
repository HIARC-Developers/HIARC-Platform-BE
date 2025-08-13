package com.hiarc.hiarc.global.solvedac;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.solvedac.dto.response.OrganizationResponse;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class SolvedAcService {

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
}
