package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberDto;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import java.nio.file.AccessDeniedException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final SeasonRepository seasonRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final SemesterMemberRepository semesterMemberRepository;

    @Transactional
    public Member fetchOrCreateFromOAuth(OAuth2User oAuth2User) {
        return memberRepository
                .findByOauthId(oAuth2User.getName())
                .orElseGet(() -> memberRepository.save(Member.createGuestOf(oAuth2User)));
    }

    @Transactional(readOnly = true)
    public MemberProfileResponse getMemberProfile(Long memberId) {
        Member member = findMemberById(memberId);

        return MemberProfileResponse.builder()
                .bojHandle(member.getBojHandle())
                .name(member.getName())
                .division(member.getRating().getDivision())
                .tier(member.getRating().getTier())
                .introduction(member.getIntroduction())
                .build();
    }

    private Member findMemberById(Long memberId) {
        return memberRepository
                .findById(memberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private Member findMemberByHandle(String handle) {
        return memberRepository
                .findByBojHandle(handle)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void updateIntroduction(Long memberId, UpdateIntroductionRequest requestDto, Long requesterId)
            throws AccessDeniedException {
        validateSelfAccess(memberId, requesterId);
        validateIntroduction(requestDto.getIntroduction());

        Member member = findMemberById(memberId);
        member.updateIntroduction(requestDto.getIntroduction());
    }

    private void validateSelfAccess(Long memberId, Long requesterId) throws AccessDeniedException {
        if (!memberId.equals(requesterId)) {
            throw new AccessDeniedException("본인만 접근할 수 있습니다.");
        }
    }

    private void validateIntroduction(String introduction) throws IllegalArgumentException {
        if (introduction != null && introduction.length() > 42) {
            throw new IllegalArgumentException("자기소개는 42자를 초과할 수 없습니다.");
        }
    }

    @Transactional(readOnly = true)
    public HitingScoreResponse getHitingScore(Long memberId) {
        Member member = findMemberById(memberId);
        Optional<Season> currentSeasonOpt = seasonRepository.findCurrentSeason(LocalDateTime.now());

        Integer seasonScore = currentSeasonOpt
                .map(season -> member.getRating().getSeasonScores().stream()
                        .filter(ss -> ss.getSeason().equals(season))
                        .map(SeasonScore::getScore)
                        .findFirst()
                        .orElse(0))
                .orElse(0);

        return HitingScoreResponse.builder()
                .seasonScore(seasonScore)
                .todayScore(member.getRating().getTodayScore())
                .totalScore(member.getRating().getTotalScore())
                .build();
    }

    @Transactional(readOnly = true)
    public StreakInfoResponse getStreakInfo(Long memberId) {
        Member member = findMemberById(memberId);
        Optional<Season> currentSeasonOpt = seasonRepository.findCurrentSeason(LocalDateTime.now());

        if (currentSeasonOpt.isEmpty()) {
            throw new NotFoundException(ErrorStatus.SEASON_NOT_FOUND);
        }

        Season currentSeason = currentSeasonOpt.get();
        LocalDate seasonStartDate =
                currentSeason.getDateTimeRange().getStartDateTime().toLocalDate();
        LocalDate seasonEndDate =
                currentSeason.getDateTimeRange().getEndDateTime().toLocalDate();

        String bitStream = member.getRating().getStreak().getBitStream();
        int seasonStreakDays = 0;
        if (bitStream != null && !bitStream.isEmpty()) {
            LocalDate today = LocalDate.now();
            for (LocalDate date = seasonStartDate; !date.isAfter(seasonEndDate); date = date.plusDays(1)) {
                int dayIndex = (int) java.time.temporal.ChronoUnit.DAYS.between(date, today);
                if (dayIndex >= 0 && dayIndex < bitStream.length() && bitStream.charAt(dayIndex) == '1') {
                    seasonStreakDays++;
                }
            }
        }

        return StreakInfoResponse.builder()
                .totalStreakDays(member.getRating().getStreak().getCurrentStreak())
                .streakStartDate(member.getRating().getStreak().getStartedAt())
                .seasonStreakDays(seasonStreakDays)
                .seasonTotalDays((int) java.time.temporal.ChronoUnit.DAYS.between(seasonStartDate, seasonEndDate) + 1)
                .build();
    }

    @Transactional(readOnly = true)
    public List<CurrentStudyParticipantResponse> getCurrentStudies(Long memberId) {
        List<StudyMember> studyMembers = studyMemberRepository.findByMemberId(memberId);
        return studyMembers.stream()
                .filter(sm -> sm.getStudy().getStudyStatus() == ActiveStatus.IN_PROGRESS)
                .map(sm -> CurrentStudyParticipantResponse.builder()
                        .studyName(sm.getStudy().getName())
                        .attendance(sm.getAttendance())
                        .assignment(sm.getAssignment())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<Object, List<PastStudyListResponse>> getPastStudies(Long memberId) {
        List<StudyMember> studyMembers = studyMemberRepository.findByMemberId(memberId);
        return studyMembers.stream()
                .filter(sm -> sm.getStudy().getStudyStatus() != ActiveStatus.IN_PROGRESS)
                .map(sm -> PastStudyListResponse.builder()
                        .semester(sm.getStudy().getSemester())
                        .studyName(sm.getStudy().getName())
                        .attendance(sm.getAttendance())
                        .assignment(sm.getAssignment())
                        .build())
                .collect(Collectors.groupingBy(PastStudyListResponse::getSemester));
    }

    @Transactional(readOnly = true)
    public StreakHeatmapResponse getStreakHeatmap(Long memberId) {
        Member member = findMemberById(memberId);
        String bitStream = member.getRating().getStreak().getBitStream();

        if (bitStream == null || bitStream.isEmpty()) {
            return StreakHeatmapResponse.builder()
                    .totalActiveDays(0)
                    .currentStreak(0)
                    .longestStreak(0)
                    .dailyActivities(List.of())
                    .build();
        }

        LocalDate today = LocalDate.now();
        List<StreakHeatmapResponse.DailyActivity> dailyActivities = new ArrayList<>();
        int totalActiveDays = 0;
        int longestStreak = 0;
        int currentStreak = 0;

        // bitStream은 역순으로 저장되어 있다고 가정 (오늘이 인덱스 0)
        for (int i = 0; i < bitStream.length(); i++) {
            LocalDate date = today.minusDays(i);
            if (bitStream.charAt(i) == '1') {
                dailyActivities.add(StreakHeatmapResponse.DailyActivity.builder()
                        .date(date)
                        .count(1)
                        .build());
                totalActiveDays++;
                currentStreak++;
            } else {
                dailyActivities.add(StreakHeatmapResponse.DailyActivity.builder()
                        .date(date)
                        .count(0)
                        .build()); // 비활성화된 날짜도 추가
                if (currentStreak > longestStreak) {
                    longestStreak = currentStreak;
                }
                currentStreak = 0;
            }
        }
        if (currentStreak > longestStreak) {
            longestStreak = currentStreak;
        }

        return StreakHeatmapResponse.builder()
                .totalActiveDays(totalActiveDays)
                .currentStreak(member.getRating().getStreak().getCurrentStreak())
                .longestStreak(longestStreak)
                .dailyActivities(dailyActivities)
                .build();
    }

    @Transactional(readOnly = true)
    public List<ExcellentSeasonResponse> getExcellentSeasons(Long memberId) {
        Member member = findMemberById(memberId);
        return member.getRating().getSeasonScores().stream()
                .filter(seasonScore -> seasonScore.getRank() != null && seasonScore.getRank() <= 10)
                .map(ExcellentSeasonResponse::of)
                .sorted((s1, s2) -> s2.getSeasonName().compareTo(s1.getSeasonName())) // 최신 시즌부터 정렬 (예시: 시즌명으로)
                .limit(10) // 최대 10개
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MemberDto> findMembersBySemester(Long semesterId) {
        List<SemesterMember> semesterMembers = semesterMemberRepository.findBySemesterId(semesterId);
        return semesterMembers.stream()
                .map(semesterMember -> {
                    Member member = semesterMember.getMember();
                    return MemberDto.builder()
                            .name(member.getName())
                            .bojHandle(member.getBojHandle())
                            .studentId(member.getStudentId())
                            .phoneAddress(member.getPhoneAddress())
                            .email(member.getEmail())
                            .department(member.getDepartment())
                            .build();
                })
                .collect(Collectors.toList());
    }
}
