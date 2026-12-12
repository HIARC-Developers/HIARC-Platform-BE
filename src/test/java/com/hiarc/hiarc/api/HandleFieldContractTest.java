package com.hiarc.hiarc.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.domain.member.dto.request.AdminCreateRequest;
import com.hiarc.hiarc.domain.member.dto.response.AdminListResponse;
import com.hiarc.hiarc.domain.member.dto.response.InstructorListResponse;
import com.hiarc.hiarc.domain.member.dto.response.MemberProfileResponse;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.hiarc.hiarc.domain.member.dto.response.MySignupInfoResponse;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingStreakRankingResponse;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitingMemberResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.StudyGroupCreateRequest;
import com.hiarc.hiarc.domain.study.dto.request.StudyGroupUpdateRequest;
import com.hiarc.hiarc.domain.study.dto.response.AdminStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentDetailResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentStatusDetailResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentStatusSimpleResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyDetailResponse;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * API 의 핸들 필드 이름 계약을 지킨다.
 *
 * <p>#193 에서 요청·응답 본문과 쿼리 파라미터의 {@code linearSolveHandle} 이 {@code handle} 로, {@code instructorLinearSolveHandle} 이
 * {@code instructorHandle} 로, {@code linearSolveHandles} 가 {@code handles} 로 바뀌었다. 엔티티 필드와 DB 컬럼은 그대로라 이름만
 * 바뀌고 동작은 같다.
 *
 * <p>예전 이름으로 보내면 Jackson 과 쿼리 파라미터 바인딩이 그 값을 버린다. 필수 값이면 400 으로 드러나지만, 선택 값인 관리자 회원 검색 필터와 조 수정의
 * {@code handles} 는 오류 없이 빠진 채로 처리된다. 핸들 검증과 관리자 추가는 빈 핸들을 400 으로 막는다. 막지 않으면 null 이 핸들 조회에 들어가
 * {@code IS NULL} 로 바뀌고, 핸들이 비어 있는 예전 회원이 여럿인 운영 DB 에서는 500 이 된다. 그 상황을 재현하려고 핸들 없는 회원 둘을 함께 심는다.
 */
class HandleFieldContractTest extends IntegrationTestSupport {

    @Autowired
    private MemberV3Repository memberV3Repository;

    @Autowired
    private RatingV3Repository ratingV3Repository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Autowired
    private StudyRepository studyRepository;

    @Autowired
    private JsonMapper jsonMapper;

    @PersistenceContext
    private EntityManager em;

    private Semester semester;
    private MemberV3 alpha;

    @BeforeEach
    void seed() {
        semester = semesterRepository.save(SemesterFixture.inProgress());
        alpha = seedApprovedMember("alpha");
        seedApprovedMember("beta");
        seedReleasedMember(91L);
        seedReleasedMember(92L);
        ratingV3Repository.save(RatingV3.createFor(alpha));
    }

    private MemberV3 seedApprovedMember(String name) {
        MemberV3 member = memberV3Repository.save(MemberFixture.regularNamed(name));
        semesterMemberV3Repository.save(SemesterMemberV3.createApprovedSemesterMember(semester, member));
        return member;
    }

    /** 핸들을 다른 계정에 넘겨 핸들이 비어 있는 회원. */
    private void seedReleasedMember(long solvedAcUserId) {
        MemberV3 member = MemberV3.createGuestOf(new SolvedAcMemberInfo(solvedAcUserId, "released" + solvedAcUserId));
        member.releaseHandle(OffsetDateTime.now());
        memberV3Repository.save(member);
    }

    private Study seedStudy(MemberV3 instructor) {
        return studyRepository.save(Study.createStudy(
                "계약 스터디",
                instructor,
                false,
                semester,
                new DateRange(LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)),
                null,
                null,
                null,
                null,
                null,
                new StudyRecruitment(
                        "주의", LocalDate.now().minusDays(10), LocalDate.now().minusDays(3)),
                true));
    }

    @Nested
    @DisplayName("응답 본문")
    class ResponseBody {

        @Test
        @DisplayName("GET /auth/me 는 handle 로 내려준다")
        void myInfo() throws Exception {
            mockMvc.perform(get("/auth/me").with(user(alpha.getId().toString())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.handle").value("alpha_handle"))
                    .andExpect(jsonPath("$.linearSolveHandle").doesNotExist());
        }

        @Test
        @DisplayName("GET /members/{memberId} 는 handle 로 내려준다")
        void memberProfile() throws Exception {
            mockMvc.perform(get("/members/" + alpha.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.handle").value("alpha_handle"))
                    .andExpect(jsonPath("$.linearSolveHandle").doesNotExist());
        }

        @Test
        @DisplayName("GET /studies/{studyId} 는 강사 핸들을 instructorHandle 로 내려준다")
        void studyDetail() throws Exception {
            Study study = seedStudy(alpha);

            mockMvc.perform(get("/studies/" + study.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.instructorHandle").value("alpha_handle"))
                    .andExpect(jsonPath("$.instructorLinearSolveHandle").doesNotExist());
        }

        @Test
        @DisplayName("GET /admin/recruitment/{semesterId}/members 는 handle 로 내려준다")
        void recruitingMembers() throws Exception {
            mockMvc.perform(get("/admin/recruitment/" + semester.getId() + "/members"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].handle").value("alpha_handle"))
                    .andExpect(jsonPath("$.content[0].linearSolveHandle").doesNotExist());
        }

        @Test
        @DisplayName("GET /rating 은 디비전·스트릭 랭킹 항목을 handle 과 새 회원 번호로 내려준다 (새 레이팅 기본값은 3 디비전)")
        void ratingOverview() throws Exception {
            mockMvc.perform(get("/rating"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.div3Ranking[*].handle").value(hasItem("alpha_handle")))
                    .andExpect(jsonPath("$.div3Ranking[*].memberId")
                            .value(hasItem(alpha.getId().intValue())))
                    .andExpect(jsonPath("$.streakRanking[*].handle").value(hasItem("alpha_handle")))
                    .andExpect(jsonPath("$.streakRanking[*].memberId")
                            .value(hasItem(alpha.getId().intValue())))
                    .andExpect(jsonPath("$..linearSolveHandle").doesNotExist());
        }
    }

    @Nested
    @DisplayName("쿼리 파라미터")
    class QueryParameter {

        @Test
        @DisplayName("GET /members/search 는 ?handle= 로 회원 번호를 찾는다")
        void memberIdByHandle() throws Exception {
            mockMvc.perform(get("/members/search").param("handle", "ALPHA_handle"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.memberId").value(alpha.getId()));
        }

        @Test
        @DisplayName("GET /members/search 는 예전 이름 ?linearSolveHandle= 를 받지 않는다")
        void memberIdRejectsOldName() throws Exception {
            mockMvc.perform(get("/members/search").param("linearSolveHandle", "alpha_handle"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("GET /admin/members 는 ?handle= 로 걸러 handle 로 내려준다")
        void adminMemberSearch() throws Exception {
            mockMvc.perform(get("/admin/members")
                            .param("semesterId", semester.getId().toString())
                            .param("handle", "alpha"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1))
                    .andExpect(jsonPath("$.content[0].handle").value("alpha_handle"))
                    .andExpect(jsonPath("$.content[0].linearSolveHandle").doesNotExist());
        }

        @Test
        @DisplayName("GET /admin/members 는 예전 이름 ?linearSolveHandle= 를 무시하고 거르지 않는다")
        void adminMemberSearchIgnoresOldName() throws Exception {
            mockMvc.perform(get("/admin/members")
                            .param("semesterId", semester.getId().toString())
                            .param("linearSolveHandle", "alpha"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(2));
        }

        @Test
        @DisplayName("GET /admin/rating/members 는 ?handle= 로 회원을 찾아 새 레이팅을 내려준다")
        void adminMemberRating() throws Exception {
            mockMvc.perform(get("/admin/rating/members").param("handle", "alpha_handle"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tier").value(0))
                    .andExpect(jsonPath("$.totalScore").value(0));
        }

        @Test
        @DisplayName("GET /admin/rating/members 는 갱신 전이라 레이팅이 없는 회원이면 RATING_NOT_FOUND")
        void adminMemberRatingBeforeFirstRefresh() throws Exception {
            mockMvc.perform(get("/admin/rating/members").param("handle", "beta_handle"))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET /admin/rating/members 에 예전 이름 ?linearSolveHandle= 만 보내면 조회 조건이 없어 400")
        void adminMemberRatingRejectsOldName() throws Exception {
            mockMvc.perform(get("/admin/rating/members").param("linearSolveHandle", "alpha_handle"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("요청 본문")
    class RequestBody {

        @ParameterizedTest(name = "POST {0}")
        @ValueSource(
                strings = {
                    "/admin/members/validate-admin",
                    "/admin/awards/validate-handle",
                    "/admin/studies/validate-instructor"
                })
        @DisplayName("핸들 검증은 handle 키로 받는다")
        void validateHandle(String url) throws Exception {
            mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"handle\":\"alpha_handle\"}"))
                    .andExpect(status().isOk());
        }

        static Stream<Arguments> oldKeyBodies() {
            String oldKey = "{\"linearSolveHandle\":\"alpha_handle\"}";
            return Stream.of(
                    argumentSet("POST /admin/members/validate-admin", "/admin/members/validate-admin", oldKey),
                    argumentSet("POST /admin/awards/validate-handle", "/admin/awards/validate-handle", oldKey),
                    argumentSet(
                            "POST /admin/studies/validate-instructor", "/admin/studies/validate-instructor", oldKey),
                    argumentSet(
                            "POST /studies/{studyId}/instructor/group/validate-student",
                            "/studies/1/instructor/group/validate-student",
                            oldKey),
                    argumentSet(
                            "POST /admin/members/admin",
                            "/admin/members/admin",
                            "{\"semesterId\":1,\"linearSolveHandle\":\"alpha_handle\",\"adminRole\":\"STAFF\"}"));
        }

        @ParameterizedTest(name = "{argumentSetName}")
        @MethodSource("oldKeyBodies")
        @DisplayName("핸들 검증과 관리자 추가에 예전 키 linearSolveHandle 을 보내면 핸들이 비어 400")
        void handleBodyRejectsOldKey(String url, String body) throws Exception {
            mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("관리자 추가·스터디 생성·조 편성 요청도 handle·handles 키로 읽는다")
        void otherRequestBodies() {
            assertThat(jsonMapper
                            .readValue("{\"handle\":\"tourist\"}", HandleValidationRequest.class)
                            .handle())
                    .isEqualTo("tourist");
            assertThat(jsonMapper
                            .readValue(
                                    "{\"semesterId\":1,\"handle\":\"tourist\",\"adminRole\":\"STAFF\"}",
                                    AdminCreateRequest.class)
                            .handle())
                    .isEqualTo("tourist");
            assertThat(jsonMapper
                            .readValue("{\"handle\":\"tourist\"}", CreateStudyRequest.class)
                            .handle())
                    .isEqualTo("tourist");
            assertThat(jsonMapper
                            .readValue(
                                    "{\"groupName\":\"1조\",\"handles\":[\"tourist\",\"jiangly\"]}",
                                    StudyGroupCreateRequest.class)
                            .handles())
                    .containsExactly("tourist", "jiangly");
            assertThat(jsonMapper
                            .readValue(
                                    "{\"groupName\":\"1조\",\"handles\":[\"tourist\"]}", StudyGroupUpdateRequest.class)
                            .handles())
                    .containsExactly("tourist");
        }
    }

    @Nested
    @DisplayName("핸들을 담는 응답 DTO 전체")
    class AllResponseDtos {

        static Stream<Arguments> responses() {
            return Stream.of(
                    dto(MyInfoResponse.class, "handle"),
                    dto(MemberProfileResponse.class, "handle"),
                    dto(MySignupInfoResponse.class, "handle"),
                    dto(MemberSearchResponse.class, "handle"),
                    dto(AdminListResponse.class, "handle"),
                    dto(InstructorListResponse.class, "handle"),
                    dto(AdminStudyInfoResponse.class, "handle"),
                    dto(StudentDetailResponse.class, "handle"),
                    dto(StudentStatusSimpleResponse.class, "handle"),
                    dto(StudentStatusDetailResponse.class, "handle"),
                    dto(AllStudyResponse.class, "instructorHandle"),
                    dto(StudyDetailResponse.class, "instructorHandle"),
                    dto(AwardResponse.class, "handle"),
                    dto(RatingScoreRankingResponse.class, "handle"),
                    dto(RatingStreakRankingResponse.class, "handle"),
                    dto(RecruitingMemberResponse.class, "handle"));
        }

        private static Arguments dto(Class<? extends Record> type, String field) {
            return argumentSet(type.getSimpleName() + " → " + field, type, field);
        }

        @ParameterizedTest(name = "{argumentSetName}")
        @MethodSource("responses")
        @DisplayName("직렬화하면 핸들 키가 있고 LinearSolve 이름의 키는 없다")
        void serializesHandle(Class<? extends Record> type, String field) throws Exception {
            Map<?, ?> json = jsonMapper.convertValue(withPlaceholders(type), Map.class);
            List<String> keys = json.keySet().stream().map(Object::toString).toList();

            assertThat(keys).contains(field);
            assertThat(keys).noneMatch(key -> key.toLowerCase(Locale.ROOT).contains("linearsolve"));
        }

        /** 정규 생성자에 문자열은 임의 값, 원시형은 기본값, 목록은 빈 목록, 나머지는 null 을 넣어 만든다. 키 이름만 보므로 값은 상관없다. */
        private Record withPlaceholders(Class<? extends Record> type) throws ReflectiveOperationException {
            Class<?>[] types = Arrays.stream(type.getRecordComponents())
                    .map(RecordComponent::getType)
                    .toArray(Class<?>[]::new);
            Object[] args = Arrays.stream(types).map(this::placeholder).toArray();
            return type.getDeclaredConstructor(types).newInstance(args);
        }

        private Object placeholder(Class<?> type) {
            if (type == String.class) {
                return "tourist";
            }
            if (type == boolean.class) {
                return false;
            }
            if (type == int.class) {
                return 0;
            }
            if (type == long.class) {
                return 0L;
            }
            if (type == List.class) {
                return List.of();
            }
            return null;
        }
    }
}
