package com.hiarc.Hiting.domain.admin.service;

import com.hiarc.Hiting.domain.admin.dto.*;
import com.hiarc.Hiting.domain.admin.entity.Date;
import com.hiarc.Hiting.domain.admin.entity.RecentEvent;
import com.hiarc.Hiting.domain.admin.entity.RecentSeason;
import com.hiarc.Hiting.domain.admin.entity.Students;
import com.hiarc.Hiting.domain.admin.repository.DateRepository;
import com.hiarc.Hiting.domain.admin.repository.RecentEventRepository;
import com.hiarc.Hiting.domain.admin.repository.RecentSeasonRepository;
import com.hiarc.Hiting.domain.admin.repository.StudentRepository;
import com.hiarc.Hiting.domain.admin.dto.LevelSolvedDTO;
import com.hiarc.Hiting.domain.hiting.dto.HitingDTO;
import com.hiarc.Hiting.domain.hiting.entity.Hiting;
import com.hiarc.Hiting.domain.hiting.entity.Solved;
import com.hiarc.Hiting.domain.hiting.repository.SolvedRepository;
import com.hiarc.Hiting.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.Hiting.global.common.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminViewService {

    private final StudentRepository studentRepository;
    private final SolvedRepository solvedRepository;
    private final DateRepository dateRepository;
    private final RecentEventRepository recentEventRepository;
    private final RecentSeasonRepository recentSeasonRepository;


    @Transactional(readOnly = true)
    public List<LevelSolvedDTO> getLevelSolved(String handle) {

        Optional<Students> student = studentRepository.findByHandle(handle);
        if (student.isEmpty()) {
            throw new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND);
        }

        List<Solved> solvedList = solvedRepository.findAllByStudentsId(student.get().getId());

        List<LevelSolvedDTO> response = solvedList.stream()
                .map(solved -> new LevelSolvedDTO(solved.getLevel(), solved.getEachSolved()))
                .collect(Collectors.toList());

        return response;
    }

    public HitingDTO getEachHiting(String handle){
        Optional<Students> student = studentRepository.findByHandle(handle);
        if (student.isEmpty()) {
            throw new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND);
        }
        Hiting hiting = student.get().getHiting();

        HitingDTO response = new HitingDTO(
                hiting.getTotalHiting(),
                hiting.getSeasonHiting(),
                hiting.getDailyHiting(),
                hiting.getEventHiting()
        );

        return response;
    }

    @Transactional(readOnly = true)
    public DateViewDTO getDate() {
        Date date = dateRepository.findTopByOrderByIdAsc()
                .orElseThrow(() -> new NotFoundException(ErrorStatus.DATE_NOT_FOUND));

        DateDTO season = new DateDTO(
                date.getSeasonStart(),
                date.getSeasonEnd()
        );

        EventDTO event = new EventDTO(
                date.getEventStart(),
                date.getEventEnd(),
                date.getEventCategory().toString(),
                date.getDetailCategory()
        );

        DateViewDTO response = new DateViewDTO(season, event);
        return response;
    }

    @Transactional(readOnly = true)
    public WrapRecentSeasonDTO wrapRecentSeason(){

        List<RecentSeasonDTO> div1List = new ArrayList<>();
        List<RecentSeasonDTO> div2List = new ArrayList<>();
        List<RecentSeasonDTO> div3List = new ArrayList<>();

        Optional <Date> opDate = dateRepository.findTopByOrderByIdAsc();
        Date date = opDate.orElse(null);

        LocalDateTime seasonStart = date.getSeasonStart();
        LocalDateTime seasonEnd = date.getSeasonEnd();

        for (int i = 1; i <= 3; i++) {
            List<RecentSeason> recentSeasons = Optional.ofNullable(recentSeasonRepository.findByDivNum(i))
                    .orElse(Collections.emptyList());

            List<RecentSeasonDTO> recentList = recentSeasons.stream()
                    .map(recentSeason -> new RecentSeasonDTO(
                            recentSeason.getName(),
                            recentSeason.getHandle(),
                            recentSeason.getTier_level(),
                            recentSeason.getTotalHiting(),
                            recentSeason.getSeasonHiting(),
                            recentSeason.getStreakStart(),
                            recentSeason.getStreakEnd()
                    ))
                    .sorted(Comparator.comparing(RecentSeasonDTO::getSeasonHiting,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();

            if (i == 1) {
                div1List = recentList;
            } else if (i == 2) {
                div2List = recentList;
            } else if (i == 3) {
                div3List = recentList;
            }

        }

        return new WrapRecentSeasonDTO(seasonStart, seasonEnd, div1List, div2List, div3List);

    }


    @Transactional(readOnly = true)
    public WrapRecentEventDTO wrapRecentEvent(){

        Optional <Date> opDate = dateRepository.findTopByOrderByIdAsc();
        Date date = opDate.orElse(null);

        LocalDateTime eventStart = date.getEventStart();
        LocalDateTime eventEnd = date.getEventEnd();
        String eventCategory = String.valueOf(date.getEventCategory());
        String detailCategory = date.getDetailCategory();

        List<RecentEvent> recentEvents = Optional.of(recentEventRepository.findAll())
                .orElse(Collections.emptyList());
        List<RecentEventDTO> eventList = recentEvents.stream()
                .map(recentEvent -> new RecentEventDTO(
                        recentEvent.getName(),
                        recentEvent.getHandle(),
                        recentEvent.getEventHiting()
                ))
                .sorted(Comparator.comparing(RecentEventDTO::getEventHiting,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();


        return new WrapRecentEventDTO(eventCategory, detailCategory, eventStart, eventEnd, eventList);

    }


}
