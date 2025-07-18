package com.hiarc.hiarc.domain.announcement.domain;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AnnouncementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnnouncementRepository repository;

    @Test
    @DisplayName("공지사항 목록 조회 성공")
    void getAnnouncements_success() throws Exception {
        // given: 공지사항 목록이 존재할 시
        repository.saveAll(List.of(new Announcement(), new Announcement(), new Announcement()));

        // when&then: API 호출 후 결과 검증
        mockMvc.perform(get("/announcements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size()").value(3));
    }

    @Test
    @DisplayName("공지사항 목록이 비어있을 경우 빈 배열을 반환한다")
    void getAnnouncements_empty() throws Exception {
        // given: DB가 비어있는 상태 (별도의 데이터 저장 X)

        // when & then: API 호출 후 결과 검증
        mockMvc.perform(get("/announcements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size()").value(0)); // JSON 배열의 크기가 0인지 확인
    }

    // ObjectMapper를 주입받아야 합니다.
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("공지사항 상세 조회 성공 - AssertJ 사용")
    void getAnnouncementDetail_success_with_AssertJ() throws Exception {
        // given
        Announcement savedAnnouncement = repository.save(new Announcement());

        // when
        MvcResult result = mockMvc.perform(get("/announcements/{id}", savedAnnouncement.getId()))
                .andExpect(status().isOk())
                .andReturn();

        // then
        String jsonResponse = result.getResponse().getContentAsString();
        // 실제로는 ApiResponse<AnnouncementDto> 같은 클래스로 변환
        // AnnouncementDto responseDto = ...

        // AssertJ로 상세 내용 검증
        // assertThat(responseDto.getId()).isEqualTo(savedAnnouncement.getId());
        // assertThat(responseDto.getTitle()).isEqualTo("테스트 제목");
    }
}
