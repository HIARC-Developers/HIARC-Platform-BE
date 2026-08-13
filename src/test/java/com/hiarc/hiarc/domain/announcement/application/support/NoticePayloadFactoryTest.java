package com.hiarc.hiarc.domain.announcement.application.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeRequest;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link NoticePayloadFactory} 단위 테스트. */
class NoticePayloadFactoryTest {

    private static final String SOURCE_URL = "https://hiarc-official.com/notices/42";

    private Study study;
    private Member author;

    @BeforeEach
    void setUp() {
        author = MemberFixture.instructor(1L);
        ReflectionTestUtils.setField(author, "linearSolveHandle", "author_handle");
        study = StudyFixture.publicWithId(10L, author);
    }

    private Announcement studyAnnouncement(String title, String content) {
        Announcement announcement = Announcement.createStudyAnnouncement(
                title, null, null, null, content, true, study.getSemester(), study);
        ReflectionTestUtils.setField(announcement, "createdBy", author);
        return announcement;
    }

    private Announcement lectureAnnouncement(String title, String content, int round) {
        Lecture lecture = Lecture.create(round, true, title, LocalDateTime.now(), LocalDateTime.now(), study);
        Announcement announcement = Announcement.createLectureAnnouncement(
                title, null, null, null, content, true, study.getSemester(), study, lecture);
        ReflectionTestUtils.setField(announcement, "createdBy", author);
        return announcement;
    }

    @Nested
    @DisplayName("제목")
    class Title {

        @Test
        @DisplayName("회차 없는 스터디 공지는 제목을 그대로 보낸다")
        void plainStudyAnnouncementKeepsTitle() {
            UpsertNoticeRequest request =
                    NoticePayloadFactory.from(studyAnnouncement("정기 모임 안내", "본문"), SOURCE_URL, 0, 0);

            assertThat(request.title()).isEqualTo("정기 모임 안내");
        }

        @Test
        @DisplayName("회차 공지는 제목 앞에 [N회차] 를 붙인다 (D29)")
        void lectureAnnouncementPrefixesRound() {
            UpsertNoticeRequest request =
                    NoticePayloadFactory.from(lectureAnnouncement("그래프 이론", "본문", 3), SOURCE_URL, 0, 0);

            assertThat(request.title()).isEqualTo("[3회차] 그래프 이론");
        }

        @Test
        @DisplayName("회차 번호가 없는 회차 공지는 가공하지 않는다")
        void lectureWithoutRoundKeepsTitle() {
            Lecture lecture = Lecture.create(null, true, "제목", null, null, study);
            Announcement announcement = Announcement.createLectureAnnouncement(
                    "제목", null, null, null, "본문", true, study.getSemester(), study, lecture);

            UpsertNoticeRequest request = NoticePayloadFactory.from(announcement, SOURCE_URL, 0, 0);

            assertThat(request.title()).isEqualTo("제목");
        }
    }

    @Nested
    @DisplayName("본문")
    class BodyMd {

        @Test
        @DisplayName("이미지·첨부가 없으면 본문을 그대로 보낸다")
        void noAttachmentsKeepsContentAsIs() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", "본문입니다"), SOURCE_URL, 0, 0);

            assertThat(request.bodyMd()).isEqualTo("본문입니다");
        }

        @Test
        @DisplayName("이미지가 있으면 말미에 안내 문구와 원본 링크를 붙인다")
        void appendsNoteWhenImagesExist() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", "본문입니다"), SOURCE_URL, 3, 0);

            assertThat(request.bodyMd()).isEqualTo("본문입니다\n\n---\n이미지 3장 — 원본에서 확인하세요: " + SOURCE_URL);
        }

        @Test
        @DisplayName("첨부만 있으면 이미지는 언급하지 않는다")
        void mentionsOnlyWhatExists() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", "본문"), SOURCE_URL, 0, 2);

            assertThat(request.bodyMd()).contains("첨부 2개").doesNotContain("이미지");
        }

        @Test
        @DisplayName("이미지와 첨부가 모두 있으면 둘 다 센다")
        void mentionsBoth() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", "본문"), SOURCE_URL, 1, 2);

            assertThat(request.bodyMd()).contains("이미지 1장 · 첨부 2개");
        }

        @Test
        @DisplayName("presigned URL 을 절대 넣지 않는다 — 60분 뒤 깨진다 (D30)")
        void neverEmbedsPresignedUrls() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", "본문"), SOURCE_URL, 5, 5);

            assertThat(request.bodyMd()).doesNotContain("X-Amz-").doesNotContain("amazonaws.com");
        }

        @Test
        @DisplayName("본문이 null 이어도 NPE 없이 빈 문자열로 처리한다")
        void nullContentIsSafe() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", null), SOURCE_URL, 0, 0);

            assertThat(request.bodyMd()).isEmpty();
        }

        @Test
        @DisplayName("content 컬럼 상한(3000자)을 채운 본문도 잘리지 않고 그대로 실린다")
        void keepsMaxLengthContent() {
            String content = "가".repeat(3000);

            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", content), SOURCE_URL, 0, 0);

            assertThat(request.bodyMd()).hasSize(3000).isEqualTo(content);
        }

        @Test
        @DisplayName("3000자 본문에 안내 문구가 붙으면 그만큼 길어진다 — LinearSolve 쪽 길이 제한은 명세에 없다")
        void appendsNoteEvenToMaxLengthContent() {
            String content = "가".repeat(3000);

            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", content), SOURCE_URL, 1, 0);

            assertThat(request.bodyMd()).hasSizeGreaterThan(3000).startsWith(content);
        }
    }

    @Nested
    @DisplayName("작성자")
    class AuthorHandle {

        @Test
        @DisplayName("작성자의 LinearSolve 핸들을 보낸다")
        void sendsAuthorHandle() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", "본문"), SOURCE_URL, 0, 0);

            assertThat(request.authorHandle()).isEqualTo("author_handle");
        }

        @Test
        @DisplayName("createdBy 가 없으면 null — 필드가 생략돼 팀 주인이 작성자가 된다")
        void nullWhenCreatedByMissing() {
            Announcement announcement = Announcement.createStudyAnnouncement(
                    "제목", null, null, null, "본문", true, study.getSemester(), study);

            UpsertNoticeRequest request = NoticePayloadFactory.from(announcement, SOURCE_URL, 0, 0);

            assertThat(request.authorHandle()).isNull();
        }

        @Test
        @DisplayName("작성자에게 핸들이 없어도 null 로 보낸다 — 빈 문자열을 보내면 없는 계정으로 조회된다")
        void nullWhenHandleBlank() {
            Member noHandle = MemberFixture.regular(2L, "   ");
            Announcement announcement = studyAnnouncement("제목", "본문");
            ReflectionTestUtils.setField(announcement, "createdBy", noHandle);

            UpsertNoticeRequest request = NoticePayloadFactory.from(announcement, SOURCE_URL, 0, 0);

            assertThat(request.authorHandle()).isNull();
        }
    }

    @Nested
    @DisplayName("고정 값")
    class FixedFields {

        @Test
        @DisplayName("isPinned 는 항상 false — 하이아크에 대응 개념이 없다 (D31)")
        void isPinnedAlwaysFalse() {
            UpsertNoticeRequest request =
                    NoticePayloadFactory.from(lectureAnnouncement("제목", "본문", 1), SOURCE_URL, 0, 0);

            assertThat(request.isPinned()).isFalse();
        }

        @Test
        @DisplayName("sourceUrl 은 받은 값을 그대로 싣는다")
        void sourceUrlPassthrough() {
            UpsertNoticeRequest request = NoticePayloadFactory.from(studyAnnouncement("제목", "본문"), SOURCE_URL, 0, 0);

            assertThat(request.sourceUrl()).isEqualTo(SOURCE_URL);
        }
    }
}
