package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberStreakDto;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.*;
import com.hiarc.hiarc.domain.recruitment.dto.response.MemberIdResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final AwardRepository awardRepository;
    private final MemberUtil memberUtil;

    @Transactional
    public Member fetchOrCreateFromOAuth(OAuth2User oAuth2User) {
        return memberRepository
                .findByOauthId(oAuth2User.getName())
                .orElseGet(() -> memberRepository.save(Member.createGuestOf(oAuth2User)));
    }

    @Transactional(readOnly = true)
    public MemberProfileResponse getMyProfile() {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));
        return getMemberProfile(memberId);
    }

    @Transactional(readOnly = true)
    public MySignupInfoResponse getMySignupInfo() {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));
        Member member = findMemberById(memberId);
        return MySignupInfoResponse.from(member);
    }

    @Transactional(readOnly = true)
    public MemberProfileResponse getMemberProfile(Long memberId) {
        Member member = findMemberById(memberId);

        if (member.getMemberRole() != MemberRole.REGULAR && member.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        // Rating과 Streak는 현재 구현되지 않았으므로 null로 설정
        MemberRatingDto rating = null;
        MemberStreakDto streak = null;

        // Award 정보 수집 - Member를 참조하는 Award 엔티티에서 데이터를 가져와서 매핑
        List<Award> memberAwards = awardRepository.findByMemberId(memberId);
        List<MemberAwardDto> awards = memberAwards.stream()
                .map(award -> new MemberAwardDto(
                        award.getId(),
                        award.getAwardDate(),
                        award.getOrganization(),
                        award.getName(),
                        award.getAwardDetail()))
                .collect(Collectors.toList());

        return MemberProfileResponse.of(member, rating, streak, awards);
    }

    private Member findMemberById(Long memberId) {
        return memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private Member findMemberByHandle(String handle) {
        return memberRepository
                .findByBojHandle(handle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void updateIntroduction(UpdateIntroductionRequest requestDto) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

        validateSelfAccess(memberId, memberId);
        validateIntroduction(requestDto.introduction());

        Member member = findMemberById(memberId);
        member.updateIntroduction(requestDto.introduction());
    }

    private void validateSelfAccess(Long memberId, Long requesterId) {
        if (!memberId.equals(requesterId)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
    }

    private void validateIntroduction(String introduction) {
        if (introduction != null && introduction.length() > 42) {
            throw new GeneralException(ErrorStatus.INVALID_MEMBER_INFO);
        }
    }

    /*
        @Transactional(readOnly = true)
        public HitingScoreResponse getHitingScore(Long memberId) {
            Member member = findMemberById(memberId);
            Season currentSeason = seasonRepository
                    .findCurrentSeason(LocalDateTime.now())
                    .orElseThrow(() -> new GeneralException(ErrorStatus.SEASON_NOT_FOUND));

            Integer seasonScore = member.getScoreForSeason(currentSeason);

            return new HitingScoreResponse(
                    seasonScore,
                    member.getRating() != null ? member.getRating().getTotalScore() : 0,
                    member.getRating() != null ? member.getRating().getTodayScore() : 0);
        }

        @Transactional(readOnly = true)
        public StreakInfoResponse getStreakInfo(Long memberId) {
            Member member = findMemberById(memberId);
            Optional<Season> currentSeasonOpt = seasonRepository.findCurrentSeason(LocalDateTime.now());

            if (currentSeasonOpt.isEmpty()) {
                throw new GeneralException(ErrorStatus.SEASON_NOT_FOUND);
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

            return new StreakInfoResponse(
                    member.getRating() != null
                            ? member.getRating().getStreak().getCurrentStreak()
                            : 0,
                    member.getRating() != null
                            ? member.getRating().getStreak().getStartedAt()
                            : null,
                    seasonStreakDays,
                    (int) java.time.temporal.ChronoUnit.DAYS.between(seasonStartDate, seasonEndDate) + 1);
        }

        @Transactional(readOnly = true)
        public List<CurrentStudyParticipantResponse> getCurrentStudies() {
            Long memberId = memberUtil.getCurrentMemberId()
                    .orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            List<Student> students = studentRepository.findByMemberId(memberId);
            return students.stream()
                    .filter(sm -> sm.getStudy().getStudyStatus() == ActiveStatus.IN_PROGRESS)
                    .map(sm -> new CurrentStudyParticipantResponse(
                            sm.getStudy().getName(),
                            sm.getAttendance(),
                            sm.getAssignment()))
                    .collect(Collectors.toList());
        }

        @Transactional(readOnly = true)
        public Map<Object, List<PastStudyListResponse>> getPastStudies() {
            Long memberId = memberUtil.getCurrentMemberId()
                    .orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            List<Student> students = studentRepository.findByMemberId(memberId);
            return students.stream()
                    .filter(sm -> sm.getStudy().getStudyStatus() != ActiveStatus.IN_PROGRESS)
                    .map(sm -> new PastStudyListResponse(
                            sm.getStudy().getSemester(),
                            sm.getStudy().getName(),
                            sm.getAttendance(),
                            sm.getAssignment()))
                    .collect(Collectors.groupingBy(
                            PastStudyListResponse::semester,
                            Collectors.toList()));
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
                            .filter(seasonScore -> seasonScore.getRanking() != null && seasonScore.getRanking() <= 10)
                            .map(ExcellentSeasonResponse::of)
                            .sorted((s1, s2) -> s2.getSeasonName().compareTo(s1.getSeasonName())) // 최신 시즌부터 정렬 (예시: 시즌명으로)
                            .limit(10) // 최대 10개
                            .collect(Collectors.toList())
                    : List.of();
        }
    */

    @Transactional(readOnly = true)
    public List<MemberDto> findMembersBySemester(Long semesterId) {
        List<SemesterMember> semesterMembers = semesterMemberRepository.findBySemesterId(semesterId);
        return semesterMembers.stream()
                .filter(semesterMember -> semesterMember.getApplicationStatus() == ApplicationStatus.APPROVED)
                .map(semesterMember -> {
                    Member member = semesterMember.getMember();
                    return new MemberDto(
                            member.getName(),
                            member.getBojHandle(),
                            member.getStudentId(),
                            member.getPhoneAddress(),
                            member.getEmail(),
                            member.getDepartment());
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MemberIdResponse getMemberId(String bojHandle) {
        Member member = memberRepository
                .findByBojHandle(bojHandle)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() != MemberRole.REGULAR && member.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        return new MemberIdResponse(member.getId());
    }
}
