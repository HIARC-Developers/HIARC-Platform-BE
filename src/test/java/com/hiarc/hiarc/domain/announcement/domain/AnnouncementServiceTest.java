package com.hiarc.hiarc.domain.announcement.domain;

import static org.assertj.core.api.Assertions.*;

import com.hiarc.hiarc.domain.announcement.application.AdminAnnounceService;
import com.hiarc.hiarc.domain.announcement.application.AnnouncementService;
import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementListResponse;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import jakarta.transaction.Transactional;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

@SpringBootTest
@Transactional
public class AnnouncementServiceTest {

    @Autowired
    private AnnouncementService announcementService;

    @Autowired
    private AdminAnnounceService adminAnnounceService;

    @Autowired
    private AnnouncementRepository repository;

    @Test
    @DisplayName("공지사항 수정에 성공한다")
    void updateAnnouncement_success() throws Exception {
        // given
        Announcement announcement = repository.save(
                Announcement.builder().title("원본 제목").description("원본 내용").build());
        String originalDescription = announcement.getDescription();
        String newDescription = "수정된 내용";
        Long id = announcement.getId();
        String title = announcement.getTitle();

        // when
        AnnouncementUpdateRequest request = new AnnouncementUpdateRequest(null, newDescription, null, null);
        AnnouncementDetailResponse response = adminAnnounceService.updateAnnouncement(announcement.getId(), request);

        // then
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(id);
        assertThat(response.getTitle()).isEqualTo(title);
        assertThat(response.getDescription()).isNotEqualTo(originalDescription);
        assertThat(response.getDescription()).isEqualTo(newDescription);
    }

    @Test
    @DisplayName("공지사항 수정 실패")
    void updateAnnouncement_fail() throws Exception {
        // given
        long nonExistentId = 999L;
        AnnouncementUpdateRequest request = new AnnouncementUpdateRequest(null, "수정된 내용", null, null);

        // when & then
        assertThatThrownBy(() -> adminAnnounceService.updateAnnouncement(nonExistentId, request))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("공지사항 등록 성공")
    void createAnnouncement_success() throws Exception {
        // given
        String title = "등록";
        String description = "성공";
        AnnouncementType type = AnnouncementType.GENERAL;
        AnnouncementRequest request = new AnnouncementRequest(title, description, type, null);

        // when
        AnnouncementDetailResponse response = adminAnnounceService.createAnnouncement(request);

        // then
        assertThat(response).isNotNull();
        assertThat(response.getTitle()).isEqualTo(title);
        assertThat(response.getDescription()).isEqualTo(description);
        assertThat(response.getType()).isEqualTo(type);
    }

    @Test
    @DisplayName("제목이 null이면 등록 실패")
    void createAnnouncement_fail_title() throws Exception {
        // given
        AnnouncementRequest request = new AnnouncementRequest(null, "제목이 없고 내용만 있음", null, null);

        // when & then
        assertThatThrownBy(() -> adminAnnounceService.createAnnouncement(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("제목은 필수 입력 항목입니다");
    }

    @Test
    @DisplayName("내용이 null이면 등록 실패")
    void createAnnouncement_fail_description() throws Exception {
        // given
        AnnouncementRequest request = new AnnouncementRequest("내용이 없고 제목만 있음", null, null, null);

        // when & then
        assertThatThrownBy(() -> adminAnnounceService.createAnnouncement(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("내용은 필수 입력 항목입니다");
    }

    @Test
    @DisplayName("공지사항 삭제 성공")
    void deleteAnnouncement_success() throws Exception {
        // given
        Announcement announcement =
                repository.save(Announcement.builder().title("제목").build());
        Long id = announcement.getId();

        // when
        adminAnnounceService.deleteAnnouncement(id);

        // then
        assertThat(repository.findById(id)).isEmpty();
    }

    @Test
    @DisplayName("없는 공지사항 삭제 실패")
    void deleteAnnouncement_fail() throws Exception {
        // given
        long nonExistentId = 999L;

        // when & then
        assertThatThrownBy(() -> adminAnnounceService.deleteAnnouncement(nonExistentId))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("공지사항 상세 조회 성공")
    void getAnnouncement_success() {
        // given
        String title = "테스트 제목";
        String description = "테스트 내용";
        Announcement savedAnnouncement = repository.save(
                Announcement.builder().title(title).description(description).build());
        Long id = savedAnnouncement.getId();

        // when
        AnnouncementDetailResponse response = announcementService.getAnnouncement(id);

        // then
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(id);
        assertThat(response.getTitle()).isEqualTo(title);
    }

    @Test
    @DisplayName("없는 공지사항 상세 조회 실패")
    void getAnnouncement_fail() {
        // given
        long nonExistentId = 999L;

        // when & then
        assertThatThrownBy(() -> announcementService.getAnnouncement(nonExistentId))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("공지사항 목록 조회 성공")
    void getAllAnnouncements_success() {
        // given
        repository.save(Announcement.builder().title("공지1").build());
        repository.save(Announcement.builder().title("공지2").build());

        // when
        List<AnnouncementDetailResponse> announcements = announcementService.getAllAnnouncements();

        // then
        assertThat(announcements).isNotNull();
        assertThat(announcements.size()).isEqualTo(2);
    }

    @Test
    @DisplayName("공지사항 검색 성공")
    void searchAnnouncements_success() {
        // given
        repository.save(Announcement.builder()
                .title("검색용 공지")
                .announcementType(AnnouncementType.GENERAL)
                .build());
        repository.save(Announcement.builder()
                .title("일반 공지")
                .announcementType(AnnouncementType.GENERAL)
                .build());
        repository.save(Announcement.builder()
                .title("검색용 아닌 공지")
                .announcementType(AnnouncementType.RATING)
                .build());

        // when
        Page<AnnouncementListResponse> result =
                announcementService.searchAnnouncements(PageRequest.of(0, 10), AnnouncementType.GENERAL, "검색용");

        // then
        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("검색용 공지");
    }

    @Test
    @DisplayName("공지사항이 없을 때 빈 목록 조회")
    void getAllAnnouncements_empty() {
        // given
        // 데이터가 없는 상태

        // when
        List<AnnouncementDetailResponse> announcements = announcementService.getAllAnnouncements();

        // then
        assertThat(announcements).isNotNull();
        assertThat(announcements).isEmpty();
    }
}
