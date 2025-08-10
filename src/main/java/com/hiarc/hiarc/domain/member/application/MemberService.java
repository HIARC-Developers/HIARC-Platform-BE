package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberStreakDto;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
    private final StreakService streakService;
    private final AwardRepository awardRepository;

    @Transactional
    public Member fetchOrCreateFromOAuth(OAuth2User oAuth2User) {
        return memberRepository
                .findByOauthId(oAuth2User.getName())
                .orElseGet(() -> memberRepository.save(Member.createGuestOf(oAuth2User)));
    }

    @Transactional(readOnly = true)
    public MemberProfileResponse getMemberProfile(Long memberId) {
        Member member = findMemberById(memberId);

        // Rating과 Streak는 현재 구현되지 않았으므로 null로 설정
        MemberRatingDto rating = null;
        MemberStreakDto streak = null;

        // Award 정보 수집 - Member를 참조하는 Award 엔티티에서 데이터를 가져와서 매핑
        List<Award> memberAwards = awardRepository.findByMemberId(memberId);
        List<MemberAwardDto> awards = memberAwards.stream()
                .map(award -> new MemberAwardDto(
                        award.getAwardDate(), award.getOrganization(), award.getName(), award.getAwardDetail()))
                .collect(Collectors.toList());

        return MemberProfileResponse.of(member, rating, streak, awards);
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
    public void updateIntroduction(Long memberId, UpdateIntroductionRequest requestDto, Long requesterId) {
        validateSelfAccess(memberId, requesterId);
        validateIntroduction(requestDto.getIntroduction());

        Member member = findMemberById(memberId);
        member.updateIntroduction(requestDto.getIntroduction());
    }

    private void validateSelfAccess(Long memberId, Long requesterId) {
        if (!memberId.equals(requesterId)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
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
        Season currentSeason = seasonRepository
                .findCurrentSeason(LocalDateTime.now())
                .orElseThrow(() -> new NotFoundException(ErrorStatus.SEASON_NOT_FOUND));

        Integer seasonScore = member.getScoreForSeason(currentSeason);

        return HitingScoreResponse.builder()
                .seasonScore(seasonScore)
                .todayScore(member.getRating() != null ? member.getRating().getTodayScore() : 0)
                .totalScore(member.getRating() != null ? member.getRating().getTotalScore() : 0)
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

        String bitStream =
                member.getRating() != null ? member.getRating().getStreak().getBitStream() : null;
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
                .totalStreakDays(
                        member.getRating() != null
                                ? member.getRating().getStreak().getCurrentStreak()
                                : 0)
                .streakStartDate(
                        member.getRating() != null
                                ? member.getRating().getStreak().getStartedAt()
                                : null)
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
        return streakService.calculateStreakHeatmap(member);
    }

    @Transactional(readOnly = true)
    public List<ExcellentSeasonResponse> getExcellentSeasons(Long memberId) {
        Member member = findMemberById(memberId);
        return member.getRating() != null
                ? member.getRating().getSeasonScores().stream()
                        .filter(seasonScore -> seasonScore.getRank() != null && seasonScore.getRank() <= 10)
                        .map(ExcellentSeasonResponse::of)
                        .sorted((s1, s2) -> s2.getSeasonName().compareTo(s1.getSeasonName())) // 최신 시즌부터 정렬 (예시: 시즌명으로)
                        .limit(10) // 최대 10개
                        .collect(Collectors.toList())
                : List.of();
    }

    @Transactional(readOnly = true)
    public Page<MemberSearchResponse> searchMembers(MemberSearchRequest request, Pageable pageable) {
        // 1. 반환 타입을 Page<MemberSearchResponse>로 변경
        // 2. 별도의 변환 과정 없이 repository의 결과를 그대로 반환
        return memberRepository.search(request, pageable);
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
