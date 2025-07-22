package com.hiarc.hiarc.domain.announcement.domain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.domain.announcement.domain.application.AnnouncementService;
import com.hiarc.hiarc.domain.announcement.domain.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementDetailResponse;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AnnouncementAdminControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AnnouncementRepository repository;

    @MockBean
    private AnnouncementService service;

    @Test
    @DisplayName("관리자는 공지사항을 성공적으로 등록한다")
    @WithMockUser(roles = "ADMIN")
    void createAnnouncement_success() throws Exception {
        // given
        AnnouncementRequest requestDto = AnnouncementRequest.builder()
                .title("새 공지 제목")
                .description("새 공지 내용")
                .type(AnnouncementType.GENERAL)
                .isPublic(true)
                .build();
        String requestBody = objectMapper.writeValueAsString(requestDto);

        given(service.createAnnouncement(any(AnnouncementRequest.class)))
                .willReturn(AnnouncementDetailResponse.builder()
                        .id(1L)
                        .title("새 공지 제목")
                        .description("새 공지 내용")
                        .type(AnnouncementType.GENERAL)
                        .build());

        // when & then
        mockMvc.perform(post("/admin/announcements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("새 공지 제목"));
    }

    @Test
    @DisplayName("로그인하지 않은 사용자가 공지 등록 시 실패한다")
    void createAnnouncement_fail_unauthenticated() throws Exception {
        // given
        AnnouncementRequest requestDto = AnnouncementRequest.builder()
                .title("제목")
                .description("내용")
                .type(AnnouncementType.GENERAL)
                .isPublic(true)
                .build();
        String requestBody = objectMapper.writeValueAsString(requestDto);

        // when & then
        mockMvc.perform(post("/admin/announcements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized()); // 401 Unauthorized 예상
    }

    @Test
    @DisplayName("일반 사용자가 공지 등록 시 실패한다")
    @WithMockUser(roles = "USER") // 👈 일반 사용자 역할
    void createAnnouncement_fail_unauthorizedRole() throws Exception {
        // given
        AnnouncementRequest requestDto = AnnouncementRequest.builder()
                .title("제목")
                .description("내용")
                .type(AnnouncementType.GENERAL)
                .isPublic(true)
                .build();
        String requestBody = objectMapper.writeValueAsString(requestDto);

        // when & then
        mockMvc.perform(post("/admin/announcements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isForbidden()); // 403 Forbidden 예상
    }

    @Test
    @DisplayName("관리자는 공지사항을 성공적으로 수정한다")
    @WithMockUser(roles = "ADMIN")
    void updateAnnouncement_success() throws Exception {
        // given
        Announcement savedAnnouncement = repository.save(
                Announcement.builder().title("원본 제목").description("원본 내용").build());
        Long targetId = savedAnnouncement.getId();

        AnnouncementUpdateRequest requestDto = AnnouncementUpdateRequest.builder()
                .title("수정된 제목")
                .description("원본 내용")
                .build();
        String requestBody = objectMapper.writeValueAsString(requestDto);

        given(service.updateAnnouncement(any(Long.class), any(AnnouncementUpdateRequest.class)))
                .willReturn(AnnouncementDetailResponse.builder()
                        .id(targetId)
                        .title("수정된 제목")
                        .description("원본 내용")
                        .type(AnnouncementType.GENERAL)
                        .build());

        // when & then
        mockMvc.perform(patch("/admin/announcements/{id}", targetId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("수정된 제목"))
                .andExpect(jsonPath("$.description").value("원본 내용"));
    }

    @Test
    @DisplayName("로그인하지 않은 사용자가 공지 수정 시 실패한다")
    void updateAnnouncement_fail_unauthenticated() throws Exception {
        // given
        Long targetId = 1L;
        AnnouncementUpdateRequest requestDto =
                AnnouncementUpdateRequest.builder().title("수정된 제목").build();
        String requestBody = objectMapper.writeValueAsString(requestDto);

        // when & then
        mockMvc.perform(patch("/admin/announcements/{id}", targetId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("일반 사용자가 공지 수정 시 실패한다")
    @WithMockUser(roles = "USER")
    void updateAnnouncement_fail_unauthorizedRole() throws Exception {
        // given
        Long targetId = 1L;
        AnnouncementUpdateRequest requestDto =
                AnnouncementUpdateRequest.builder().title("수정된 제목").build();
        String requestBody = objectMapper.writeValueAsString(requestDto);

        // when & then
        mockMvc.perform(patch("/admin/announcements/{id}", targetId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("관리자는 공지 삭제를 성공한다")
    @WithMockUser(roles = "ADMIN")
    void deleteAnnouncement_success() throws Exception {
        // given
        Announcement savedAnnouncement = repository.save(
                Announcement.builder().title("제목").description("내용").build());
        Long targetId = savedAnnouncement.getId();

        doNothing().when(service).deleteAnnouncement(targetId);

        // when & then
        mockMvc.perform(delete("/admin/announcements/{id}", targetId)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("로그인하지 않은 사용자는 공지 삭제를 실패한다")
    void deleteAnnouncement_fail_unauthenticated() throws Exception {
        // given
        Long targetId = 1L;
        doNothing().when(service).deleteAnnouncement(targetId);

        // when & then
        mockMvc.perform(delete("/admin/announcements/{id}", targetId)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("일반 사용자는 공지 삭제를 실패한다")
    @WithMockUser(roles = "USER")
    void deleteAnnouncement_fail_unauthorizedRole() throws Exception {
        // given
        Long targetId = 1L;
        doNothing().when(service).deleteAnnouncement(targetId);

        // when & then
        mockMvc.perform(delete("/admin/announcements/{id}", targetId)).andExpect(status().isForbidden());
    }
}
