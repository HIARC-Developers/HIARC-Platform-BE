package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 하이아크 웹 프론트의 공개 주소.
 *
 * <p>서버가 자기 주소를 알아야 하는 이유는 하나뿐이다 — LinearSolve 로 보내는 공지 본문에 <b>원본 링크</b>를 붙여야 하기 때문이다
 * (부록 A D30). 공지 이미지·첨부는 60분 만료 presigned URL 이라 본문에 넣으면 한 시간 뒤 깨진다. 그래서 이미지는 보내지 않고
 * "원본에서 확인하세요" 링크로 유도한다.
 *
 * <p>요청의 {@code Host} 헤더에서 유추하지 않는다 — 공지 동기화는 비동기 이벤트 리스너에서 도는 배치성 흐름이라 그 시점에
 * 요청이 없다. 설정으로 주입받아야 한다.
 */
@ConfigurationProperties(prefix = "hiarc.web")
public record WebProperties(String baseUrl) {

    /** 공지 상세 페이지의 공개 URL. {@code base-url} 끝의 슬래시 유무에 흔들리지 않도록 여기서 한 번에 정규화한다. */
    public String noticeUrl(Long announcementId) {
        return normalizedBaseUrl() + "/notices/" + announcementId;
    }

    private String normalizedBaseUrl() {
        if (baseUrl == null) {
            return "";
        }
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
