package com.hiarc.hiarc.domain.announcement.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.domain.announcement.domain.dto.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.domain.dto.AnnouncementListResponse;
import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AnnouncementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AnnouncementService announcementService;

    @Test
    @DisplayName("페이지네이션과 검색어로 공지 목록 조회 시 성공한다")
    void getAnnouncements_withPaginationAndQuery_success() throws Exception {
        // given
        List<AnnouncementListResponse> noticeList = List.of(AnnouncementListResponse.builder()
                .announcementType(AnnouncementType.GENERAL)
                .build());
        Page<AnnouncementListResponse> responsePage = new PageImpl<>(noticeList, PageRequest.of(0, 5), 1);

        given(announcementService.searchAnnouncements(any(Pageable.class), any(AnnouncementType.class), anyString()))
                .willReturn(responsePage);

        // when & then
        mockMvc.perform(get("/announcements")
                        .param("page", "1")
                        .param("size", "5")
                        .param("announcementType", "GENERAL")
                        .param("query", "제목"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notices.length()").value(1))
                .andExpect(jsonPath("$.data.pageInfo.currentPage").value(1));
    }

    @Test
    @DisplayName("파라미터 없이 공지 목록 조회 시 기본값으로 성공한다")
    void getAnnouncements_success_noParams() throws Exception {
        // given
        List<AnnouncementListResponse> noticeList = List.of(
                AnnouncementListResponse.builder().build(),
                AnnouncementListResponse.builder().build());
        Page<AnnouncementListResponse> responsePage = new PageImpl<>(noticeList, PageRequest.of(0, 10), 2);

        given(announcementService.searchAnnouncements(any(Pageable.class), any(), any()))
                .willReturn(responsePage);

        // when & then
        mockMvc.perform(get("/announcements")) // 파라미터 없이 호출
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notices.length()").value(2))
                .andExpect(jsonPath("$.data.pageInfo.totalElements").value(2));
    }

    @Test
    @DisplayName("공지 목록이 비어있을 경우 빈 목록과 페이지 정보를 반환한다")
    void getAnnouncements_empty() throws Exception {
        // given
        given(announcementService.searchAnnouncements(any(Pageable.class), any(), any()))
                .willReturn(Page.empty());

        // when & then
        mockMvc.perform(get("/announcements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notices.length()").value(0))
                .andExpect(jsonPath("$.data.pageInfo.totalElements").value(0));
    }

    @Test
    @DisplayName("공지사항 상세 조회 성공")
    void getAnnouncementDetail_success() throws Exception {
        // given
        Long targetId = 1L;
        AnnouncementDetailResponse responseDto = AnnouncementDetailResponse.builder()
                .id(targetId)
                .title("테스트 제목")
                .description("테스트 내용")
                .type(AnnouncementType.GENERAL)
                .build();
        given(announcementService.getAnnouncement(targetId)).willReturn(responseDto);

        // when
        MvcResult result = mockMvc.perform(get("/announcements/{id}", targetId))
                .andExpect(status().isOk())
                .andReturn();

        // then
        String jsonResponse = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        ApiResponse<AnnouncementDetailResponse> apiResponse =
                objectMapper.readValue(jsonResponse, new TypeReference<>() {});
        AnnouncementDetailResponse data = apiResponse.getData();

        assertThat(data.getId()).isEqualTo(targetId);
        assertThat(data.getTitle()).isEqualTo("테스트 제목");
    }

    @Test
    @DisplayName("존재하지 않는 id의 공지사항 조회 시 실패")
    void getAnnouncementDetail_fail_notFound() throws Exception {
        // given
        Long nonExistentId = 999L;
        given(announcementService.getAnnouncement(nonExistentId))
                .willThrow(new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        // when & then
        mockMvc.perform(get("/announcements/{id}", nonExistentId)).andExpect(status().isNotFound());
    }
}
