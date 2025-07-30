package com.hiarc.hiarc.domain.member.domain;

import static org.junit.jupiter.api.Assertions.*;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.rating.dao.RatingRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.domain.*;
import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.domain.vo.Assignment;
import com.hiarc.hiarc.domain.study.domain.vo.Attendance;
import jakarta.transaction.Transactional;
import java.nio.file.AccessDeniedException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

@SpringBootTest
@Transactional
public class MemberServiceTest {

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private SeasonRepository seasonRepository;

    @Autowired
    private StudyRepository studyRepository;

    @Autowired
    private StudyMemberRepository studyMemberRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private RatingRepository ratingRepository;

    private Member testMember;

    @BeforeEach
    void setUp() {
        Rating rating = Rating.builder()
                .tier(Tier.BRONZE_5)
                .division(Division.DIV_2)
                .streak(new Streak("1101", 2, LocalDate.now().minusDays(1)))
                .solved(new Solved(new byte[0], 0, null))
                .totalScore(100)
                .todayScore(10)
                .build();

        ratingRepository.save(rating);

        testMember = Member.builder()
                .oauthId("test-oauth-id")
                .name("testUser")
                .bojHandle("testBojHandle")
                .rating(rating)
                .build();
        memberRepository.save(testMember);
    }

    @Test
    @DisplayName("OAuth를 통해 기존 회원 조회 성공")
    void fetchOrCreateFromOAuth_memberExists() {
        // given
        String oauthId = "test-oauth-id";
        String name = "testUser";
        Collection<? extends GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        Map<String, Object> attributes = Map.of("id", oauthId, "name", name);
        OAuth2User oAuth2User = new DefaultOAuth2User(authorities, attributes, "id");

        // when
        Member foundMember = memberService.fetchOrCreateFromOAuth(oAuth2User);

        // then
        assertNotNull(foundMember);
        assertEquals(oauthId, foundMember.getOauthId());
        assertEquals(name, foundMember.getName());
        assertEquals(testMember.getId(), foundMember.getId());
    }

    @Test
    @DisplayName("OAuth를 통해 새로운 회원 생성 성공")
    void fetchOrCreateFromOAuth_memberCreated() {
        // given
        String newOauthId = "new-oauth-id";
        String newName = "newTestUser";
        Collection<? extends GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        Map<String, Object> attributes = Map.of("id", newOauthId, "name", newName);
        OAuth2User oAuth2User = new DefaultOAuth2User(authorities, attributes, "id");

        // when
        Member createdMember = memberService.fetchOrCreateFromOAuth(oAuth2User);

        // then
        assertNotNull(createdMember);
        assertEquals(newOauthId, createdMember.getOauthId());
        assertEquals(newName, createdMember.getName());
        assertNotNull(createdMember.getId());
        assertEquals(
                1,
                memberRepository.findAll().stream()
                        .filter(m -> m.getOauthId().equals(newOauthId))
                        .count());
    }

    @Test
    @DisplayName("회원 프로필 조회 성공")
    public void getMemberProfile_success() {
        // when
        MemberProfileResponse response = memberService.getMemberProfile(testMember.getId());

        // then
        assertNotNull(response);
        assertEquals(testMember.getBojHandle(), response.getBojHandle());
        assertEquals(testMember.getName(), response.getName());
        assertEquals(testMember.getRating().getDivision(), response.getDivision());
        assertEquals(testMember.getRating().getTier(), response.getTier());
    }

    @Test
    @DisplayName("자기소개 수정 성공")
    public void updateIntroduction_success() throws AccessDeniedException {
        // given
        String newIntroduction = "Updated introduction.";
        UpdateIntroductionRequest requestDto = UpdateIntroductionRequest.builder()
                .introduction(newIntroduction)
                .build();

        // when
        memberService.updateIntroduction(testMember.getId(), requestDto, testMember.getId());

        // then
        Member updatedMember = memberRepository.findById(testMember.getId()).get();
        assertEquals(newIntroduction, updatedMember.getIntroduction());
    }

    @Test
    @DisplayName("하이팅 점수 조회 성공")
    void getHitingScore_success() {
        // given
        LocalDateTime fixedDateTime = LocalDateTime.of(2025, 7, 23, 10, 0, 0);
        Season currentSeason = Season.builder()
                .description("2025 Season 1")
                .dateTimeRange(new DateTimeRange(fixedDateTime.minusDays(10), fixedDateTime.plusDays(10)))
                .build();
        seasonRepository.save(currentSeason);

        testMember
                .getRating()
                .getSeasonScores()
                .add(SeasonScore.builder().season(currentSeason).score(50).build());
        memberRepository.save(testMember);

        // when
        HitingScoreResponse response = memberService.getHitingScore(testMember.getId());

        // then
        assertEquals(50, response.getSeasonScore());
        assertEquals(10, response.getTodayScore());
        assertEquals(100, response.getTotalScore());
    }

    @Test
    @DisplayName("스트릭 정보 조회 성공")
    void getStreakInfo_success() {
        // given
        LocalDateTime fixedDateTime = LocalDateTime.of(2025, 7, 23, 10, 0, 0);
        Season currentSeason = Season.builder()
                .description("2025 Season 1")
                .dateTimeRange(new DateTimeRange(fixedDateTime.minusDays(5), fixedDateTime.plusDays(5)))
                .build();
        seasonRepository.save(currentSeason);

        // when
        StreakInfoResponse response = memberService.getStreakInfo(testMember.getId());

        // then
        assertNotNull(response);
        assertEquals(2, response.getTotalStreakDays());
        assertEquals(LocalDate.now().minusDays(1), response.getStreakStartDate());
        // The logic for seasonStreakDays needs careful implementation based on bitstream and dates.
    }

    @Test
    @DisplayName("우수 시즌 목록 조회 성공")
    void getExcellentSeasons_success() {
        // given
        Season season1 = seasonRepository.save(
                Season.builder().description("2024 Season 2").build());
        Season season2 = seasonRepository.save(
                Season.builder().description("2025 Season 1").build());
        testMember
                .getRating()
                .getSeasonScores()
                .add(SeasonScore.builder().season(season1).rank(5).build());
        testMember
                .getRating()
                .getSeasonScores()
                .add(SeasonScore.builder().season(season2).rank(11).build());
        memberRepository.save(testMember);

        // when
        List<ExcellentSeasonResponse> response = memberService.getExcellentSeasons(testMember.getId());

        // then
        assertEquals(1, response.size());
        assertEquals("2024 Season 2", response.get(0).getSeasonName());
    }

    @Test
    @DisplayName("스트릭 히트맵 조회 성공")
    void getStreakHeatmap_success() {
        // when
        StreakHeatmapResponse response = memberService.getStreakHeatmap(testMember.getId());

        // then
        assertNotNull(response);
        assertEquals(3, response.getTotalActiveDays()); // Based on "1101"
        assertEquals(2, response.getCurrentStreak());
        assertEquals(2, response.getLongestStreak());
        assertEquals(4, response.getDailyActivities().size());
    }

    @Test
    @DisplayName("현재 참여중인 스터디 조회 성공")
    void getCurrentStudies_success() {
        // given
        Study activeStudy = studyRepository.save(Study.builder()
                .name("Active Study")
                .studyStatus(ActiveStatus.IN_PROGRESS)
                .build());
        Study inactiveStudy = studyRepository.save(Study.builder()
                .name("Inactive Study")
                .studyStatus(ActiveStatus.CLOSED)
                .build());
        studyMemberRepository.save(StudyMember.builder()
                .member(testMember)
                .study(activeStudy)
                .attendance(new Attendance(new byte[0], new HashMap<>()))
                .assignment(new Assignment(new byte[0], new HashMap<>()))
                .build());
        studyMemberRepository.save(StudyMember.builder()
                .member(testMember)
                .study(inactiveStudy)
                .attendance(new Attendance(new byte[0], new HashMap<>()))
                .assignment(new Assignment(new byte[0], new HashMap<>()))
                .build());

        // when
        List<CurrentStudyParticipantResponse> response = memberService.getCurrentStudies(testMember.getId());

        // then
        assertEquals(1, response.size());
        assertEquals("Active Study", response.get(0).getStudyName());
    }

    @Test
    @DisplayName("지난 스터디 조회 성공")
    void getPastStudies_success() {
        // given
        Semester semester = Semester.builder()
                .semesterYear(2024)
                .semesterType(SemesterType.FIRST)
                .build();
        semesterRepository.save(semester); // Semester를 먼저 저장

        Study activeStudy = studyRepository.save(Study.builder()
                .name("Active Study")
                .studyStatus(ActiveStatus.IN_PROGRESS)
                .semester(semester)
                .build());
        Study inactiveStudy = studyRepository.save(Study.builder()
                .name("Inactive Study")
                .studyStatus(ActiveStatus.CLOSED)
                .semester(semester)
                .build());
        studyMemberRepository.save(StudyMember.builder()
                .member(testMember)
                .study(activeStudy)
                .attendance(new Attendance(new byte[0], new HashMap<>()))
                .assignment(new Assignment(new byte[0], new HashMap<>()))
                .build());
        studyMemberRepository.save(StudyMember.builder()
                .member(testMember)
                .study(inactiveStudy)
                .attendance(new Attendance(new byte[0], new HashMap<>()))
                .assignment(new Assignment(new byte[0], new HashMap<>()))
                .build());

        // when
        Map<Object, List<PastStudyListResponse>> response = memberService.getPastStudies(testMember.getId());

        // then
        assertEquals(1, response.size());
        assertTrue(response.containsKey(semester));
        assertEquals(1, response.get(semester).size());
        assertEquals("Inactive Study", response.get(semester).get(0).getStudyName());
    }
}
