package com.hiarc.hiarc.domain.announcement.application.support;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeRequest;
import java.util.ArrayList;
import java.util.List;
import org.springframework.util.StringUtils;

/**
 * 하이아크 공지를 LinearSolve 공지 페이로드로 옮긴다.
 *
 * <p><b>이미지·첨부는 보내지 않는다</b>(부록 A D30). 이미지는 S3 에 있고 조회 URL 이 <b>60분 만료 presigned URL</b> 이라
 * 본문에 박아 넣으면 한 시간 뒤 전부 깨진다. 대신 몇 개가 있는지만 알리고 원본 링크로 유도한다. 영속 URL 도입은 후속 과제다.
 *
 * <p>순수 함수다 — 리포지토리·시계·설정을 참조하지 않는다. 이미지·첨부 개수와 원본 URL 은 호출부가 넘긴다.
 */
public final class NoticePayloadFactory {

    /** 본문과 안내 문구를 가르는 구분선. */
    private static final String ATTACHMENT_NOTE_SEPARATOR = "\n\n---\n";

    private NoticePayloadFactory() {}

    /**
     * @param sourceUrl 하이아크 원본 공지 URL ({@code WebProperties.noticeUrl})
     * @param imageCount 이 공지에 달린 이미지 수 — 0 이면 안내 문구를 붙이지 않는다
     * @param attachmentCount 이 공지에 달린 첨부 수
     */
    public static UpsertNoticeRequest from(
            Announcement announcement, String sourceUrl, int imageCount, int attachmentCount) {
        return new UpsertNoticeRequest(
                title(announcement),
                bodyMd(announcement, sourceUrl, imageCount, attachmentCount),
                authorHandle(announcement),
                // 하이아크에 고정 공지 개념이 없다 (부록 A D31).
                false,
                sourceUrl);
    }

    /**
     * 회차 공지는 제목 앞에 {@code [N회차]} 를 붙인다(부록 A D29).
     *
     * <p>LinearSolve 공지 목록에는 회차라는 개념이 없어, 붙이지 않으면 "1주차 모임" 같은 제목들이 구분 없이 늘어선다. 하이아크
     * 원본 제목은 건드리지 않는다 — 가공은 전송용이다.
     */
    private static String title(Announcement announcement) {
        Lecture lecture = announcement.getLecture();
        if (lecture == null || lecture.getRound() == null) {
            return announcement.getTitle();
        }
        return "[" + lecture.getRound() + "회차] " + announcement.getTitle();
    }

    private static String bodyMd(Announcement announcement, String sourceUrl, int imageCount, int attachmentCount) {
        String content = announcement.getContent() == null ? "" : announcement.getContent();
        if (imageCount <= 0 && attachmentCount <= 0) {
            return content;
        }
        return content + ATTACHMENT_NOTE_SEPARATOR + attachmentNote(sourceUrl, imageCount, attachmentCount);
    }

    /** 있는 것만 센다 — 이미지만 있는 공지에 "첨부 0개" 라고 적으면 그게 더 헷갈린다. */
    private static String attachmentNote(String sourceUrl, int imageCount, int attachmentCount) {
        List<String> parts = new ArrayList<>();
        if (imageCount > 0) {
            parts.add("이미지 " + imageCount + "장");
        }
        if (attachmentCount > 0) {
            parts.add("첨부 " + attachmentCount + "개");
        }
        return String.join(" · ", parts) + " — 원본에서 확인하세요: " + sourceUrl;
    }

    /**
     * 작성자 핸들. 없으면 {@code null} 을 넘겨 필드를 생략시키고, LinearSolve 가 팀 주인을 작성자로 세운다.
     *
     * <p>{@code createdBy} 는 감사 필드라 이벤트 리스너·배치가 만든 공지에는 비어 있을 수 있다.
     */
    private static String authorHandle(Announcement announcement) {
        Member createdBy = announcement.getCreatedBy();
        if (createdBy == null) {
            return null;
        }
        String handle = createdBy.getLinearSolveHandle();
        return StringUtils.hasText(handle) ? handle : null;
    }
}
