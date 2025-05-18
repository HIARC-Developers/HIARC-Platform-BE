package com.hiarc.Hiting.domain.hiting.service;

import static com.hiarc.Hiting.global.enums.TierCategory.fromLeveltoTierRating;

import com.hiarc.Hiting.domain.admin.dto.SolvedResponseDTO;
import com.hiarc.Hiting.domain.admin.entity.Date;
import com.hiarc.Hiting.domain.admin.entity.RecentSeason;
import com.hiarc.Hiting.domain.admin.entity.Students;
import com.hiarc.Hiting.domain.admin.repository.DateRepository;
import com.hiarc.Hiting.domain.admin.repository.RecentSeasonRepository;
import com.hiarc.Hiting.domain.admin.repository.StudentRepository;
import com.hiarc.Hiting.domain.admin.service.SolvedAcService;
import com.hiarc.Hiting.domain.hiting.entity.Hiting;
import com.hiarc.Hiting.domain.hiting.entity.Solved;
import com.hiarc.Hiting.domain.hiting.entity.Streak;
import com.hiarc.Hiting.domain.hiting.repository.HitingRepository;
import com.hiarc.Hiting.domain.hiting.repository.SolvedRepository;
import com.hiarc.Hiting.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.Hiting.global.common.exception.NotFoundException;
import com.hiarc.Hiting.global.enums.DefaultDate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HitingService {

    private final HitingRepository hitingRepository;
    private final SolvedRepository solvedRepository;
    private final StudentRepository studentsRepository;
    private final SolvedAcService solvedAcService;
    private final StreakService streakService;
    private final DateRepository dateRepository;
    private final RecentSeasonRepository recentSeasonRepository;

    @Scheduled(fixedRate = 900000)
    @Transactional
    public void realTimeHitings() {

        LocalDateTime today = LocalDateTime.now();
        int hour = LocalDateTime.now().getHour();
        if (hour > 6 && hour < 7) {
            return;
        }
        LocalDateTime defaultStart = DefaultDate.DEFAULT_START.getDateTime();
        LocalDateTime defaultEnd = DefaultDate.DEFAULT_END.getDateTime();

        Optional<Date> dateOptional = dateRepository.findTopByOrderByIdAsc();
        Date date = dateOptional.orElseThrow(() -> new NotFoundException(ErrorStatus.DATE_NOT_FOUND));

        boolean isSeason = (!Objects.equals(date.getSeasonStart(), defaultStart)
                        && !Objects.equals(date.getSeasonEnd(), defaultEnd))
                && !today.isBefore(date.getSeasonStart())
                && !today.isAfter(date.getSeasonEnd());
        boolean isEvent = (!Objects.equals(date.getSeasonStart(), defaultStart)
                        && !Objects.equals(date.getSeasonEnd(), defaultEnd))
                && !today.isBefore(date.getEventStart())
                && !today.isAfter(date.getEventEnd());

        List<Students> allStudents = studentsRepository.findAllWithRelations();
        if (allStudents.isEmpty()) {
            throw new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND);
        }

        if (hour < 6) {
            today = today.minusDays(1);
        }
        LocalDate todayDate = today.toLocalDate();

        List<Solved> allSolved = solvedRepository.findAllByStudentsIn(allStudents);

        // Map<Students, Map<Level, Solved>>
        Map<Students, Map<Integer, Solved>> solvedByStudentMap = allSolved.stream()
                .collect(Collectors.groupingBy(
                        Solved::getStudents, Collectors.toMap(Solved::getLevel, Function.identity())));

        List<RecentSeason> allRecentSeasons = recentSeasonRepository.findAll(); // 1 query
        Map<String, RecentSeason> recentSeasonMap =
                allRecentSeasons.stream().collect(Collectors.toMap(RecentSeason::getHandle, Function.identity()));

        for (Students student : allStudents) {

            String handle = student.getHandle();
            Hiting hiting = student.getHiting();
            Streak streak = student.getStreak();
            List<SolvedResponseDTO> solvedList = solvedAcService.SolvedListByHandle(handle);

            // Map<level, solvedNow>
            Map<Integer, Integer> newSolvedMap = solvedList.stream()
                    .collect(Collectors.toMap(SolvedResponseDTO::getLevel, SolvedResponseDTO::getSolved));
            // Map<level, Solved entity>
            Map<Integer, Solved> dbMap = solvedByStudentMap.getOrDefault(student, Map.of());

            int delta = 0;
            for (int level = 0; level <= 30; level++) {
                int solvedNow = newSolvedMap.getOrDefault(level, 0);

                if (dbMap.containsKey(level)) { // 이미 존재할경우
                    Solved solved = dbMap.get(level);
                    int solvedBefore = solved.getEachSolved();
                    if (solvedNow > solvedBefore) {
                        solved.updateEachSolved(solvedNow);
                        delta += (solvedNow - solvedBefore) * fromLeveltoTierRating(level);
                    }

                } else {
                    if (solvedNow > 0) {
                        Solved newSolved = Solved.builder()
                                .level(level)
                                .eachSolved(solvedNow)
                                .students(student)
                                .build();
                        solvedRepository.save(newSolved);
                        delta += solvedNow * fromLeveltoTierRating(level);
                    }
                }
            }

            if (isEvent) {
                delta = delta * 2;
                hiting.addEventHiting(delta);
            } else {
                hiting.updateEventHiting(0);
            }

            hiting.addDailyHiting(delta);
            hiting.addTotalHiting(delta);

            if (isSeason) {
                hiting.addSeasonHiting(delta);
            } else {
                RecentSeason recent = recentSeasonMap.get(student.getHandle());
                int recentTotalHiting = (recent != null) ? recent.getTotalHiting() : 0;
                int mainHiting = hiting.getTotalHiting() - recentTotalHiting;
                hiting.updateSeasonHiting(mainHiting);
            }

            if (!streak.isDailyStreak()) {
                boolean dailyStreak =
                        streakService.calculateDailyStreak(student.getTier_level(), hiting.getDailyHiting());

                if (dailyStreak) {
                    streak.updateDailyStreak(true);
                    if (streak.getStreakEnd().equals(defaultEnd.toLocalDate())) {
                        streak.updateStreakStart(todayDate);
                        streak.updateStreakEnd(todayDate);
                    } else {
                        streak.updateStreakEnd(todayDate);
                    }
                }
            }
        }
    }

    @Scheduled(cron = "0 0 6 * * *", zone = "Asia/Seoul")
    @Transactional
    public void resetDailyHiting() {
        hitingRepository.resetDailyHitingForAll();
    }
}
