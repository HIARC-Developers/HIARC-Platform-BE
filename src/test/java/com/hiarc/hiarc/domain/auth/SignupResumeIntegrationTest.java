package com.hiarc.hiarc.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 가입 이어쓰기 통합 테스트 (MockMvc).
 *
 * <p>확인 대상은 <b>이메일 인증을 마치기 전에 이탈했다 돌아온 사용자가 어디까지 복구되는가</b>다. draft 저장소(Redis)는 상위 클래스에서 목킹되므로 여기서 보는 것은
 * HTTP 계약 — 부분 입력이 저장되고, {@code /auth/me} 가 남은 단계를 알려주는지다.
 */
class SignupResumeIntegrationTest extends IntegrationTestSupport {

    private static final String DRAFT_URL = "/auth/signup/draft";
    private static final String ME_URL = "/auth/me";

    @Autowired
    private MemberV3Repository memberV3Repository;

    @Autowired
    private SemesterRepository semesterRepository;

    private MemberV3 member;

    @BeforeEach
    void setUp() {
        // 모집 중이어야 signup 이 이메일 인증 가드까지 도달한다 — 없으면 그 앞의 학기 가드에서 끝난다.
        semesterRepository.save(SemesterFixture.recruitingNow(null));

        member = memberV3Repository.save(MemberFixture.guest(null));
        // 픽스처는 인증을 마친 상태로 조립된다 — 인증 이전(이탈 시점) 상태로 되돌린다.
        ReflectionTestUtils.setField(member, "email", null);
        ReflectionTestUtils.setField(member, "emailVerifiedAt", null);
    }

    /** 이름과 학번만 채운 작성 중 상태 — SignupRequest 였다면 검증에서 걸릴 값이다. */
    private String partialDraftBody() {
        return "{\"name\":\"홍길동\",\"studentId\":\"C123456\"}";
    }

    @Test
    @DisplayName("필수값이 비어 있어도 작성 중인 폼을 저장한다")
    void savesPartialDraft() throws Exception {
        mockMvc.perform(put(DRAFT_URL)
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partialDraftBody()))
                .andExpect(status().isNoContent());

        verify(signupDraftRedisService).save(org.mockito.ArgumentMatchers.eq(member.getId()), any());
    }

    @Test
    @DisplayName("돌아온 사용자는 저장해 둔 폼을 그대로 돌려받는다")
    void restoresDraftOnReturn() throws Exception {
        given(signupDraftRedisService.find(member.getId())).willReturn(Optional.of(partialDraftBody()));

        mockMvc.perform(get(DRAFT_URL).with(user(member.getId().toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.draft.name").value("홍길동"))
                .andExpect(jsonPath("$.draft.studentId").value("C123456"));
    }

    @Test
    @DisplayName("저장된 폼이 없으면 exists=false")
    void reportsNoDraft() throws Exception {
        given(signupDraftRedisService.find(member.getId())).willReturn(Optional.empty());

        mockMvc.perform(get(DRAFT_URL).with(user(member.getId().toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false));
    }

    @Test
    @DisplayName("/auth/me 가 남은 가입 단계를 알려준다 — 재로그인 없이도 이어서 진행할 수 있다")
    void exposesRemainingSignupStage() throws Exception {
        given(signupDraftRedisService.exists(member.getId())).willReturn(true);

        mockMvc.perform(get(ME_URL).with(user(member.getId().toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.needEmailVerification").value(true))
                .andExpect(jsonPath("$.isSignupCompleted").value(false))
                .andExpect(jsonPath("$.hasSignupDraft").value(true));
    }

    @Test
    @DisplayName("이메일 인증을 마치면 needEmailVerification 이 false 로 바뀐다")
    void reflectsCompletedEmailVerification() throws Exception {
        member.verifyEmail("hong@mail.hongik.ac.kr");
        memberV3Repository.save(member);

        mockMvc.perform(get(ME_URL).with(user(member.getId().toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.needEmailVerification").value(false));
    }

    @Test
    @DisplayName("이메일 미인증 상태에서는 draft 가 있어도 가입이 차단된다 (AUTH4018)")
    void blocksSignupBeforeEmailVerification() throws Exception {
        String signupBody = """
                {"name":"홍길동","phoneAddress":"010-1234-5678","studentId":"C123456",
                 "department":"컴퓨터공학과","isDoubleMajor":false,"grade":"FRESHMAN",
                 "absenceStatus":"ENROLLED","languages":["Java"],"languageLevel":"중급",
                 "motivations":["알고리즘"],"expectedActivity":"스터디"}
                """;

        mockMvc.perform(post("/auth/signup")
                        .with(user(member.getId().toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH4018"));

        assertThat(reload().getIsSignupCompleted()).isFalse();
    }

    private MemberV3 reload() {
        return memberV3Repository.findById(member.getId()).orElseThrow();
    }
}
