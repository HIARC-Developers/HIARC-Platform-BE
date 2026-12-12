package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 레이팅 조회 애플리케이션 서비스 (구 global/util/RatingUtil 조회 계열 — M2-3에서 이동, RatingUtil 삭제).
 *
 * <p>#196 에서 프로필 레이팅 블록과 시즌·이벤트 랭킹 지연 채움을 걷어냈다. 둘 다 구 회원에 묶인 {@code rating_v2}·{@code
 * season_score_v2}·{@code event_score_v2} 를 읽거나 쓰는 경로였고, 새 회원의 레이팅은 #197 이 새로 만든다.
 */
@Service
@RequiredArgsConstructor
public class RatingQueryService {

    private final SeasonRepository seasonRepository;
    private final EventRepository eventRepository;

    @Transactional(readOnly = true)
    public Optional<Season> getCurrentSeason() {
        return seasonRepository.findAll().stream().filter(Season::isInProgress).findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Event> getCurrentEvent() {
        return eventRepository.findAll().stream().filter(Event::isInProgress).findFirst();
    }
}
