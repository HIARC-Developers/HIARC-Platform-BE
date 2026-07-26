package com.hiarc.hiarc.global.modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.IncompleteEventPublications;

/** {@link EventRetryManager} 단위 테스트 — 재제출 Predicate의 판정 창을 검증한다. */
@ExtendWith(MockitoExtension.class)
class EventRetryManagerTest {

    @Mock
    private IncompleteEventPublications incompletePublications;

    @InjectMocks
    private EventRetryManager eventRetryManager;

    @Captor
    private ArgumentCaptor<Predicate<EventPublication>> predicateCaptor;

    private EventPublication publicationAgedSeconds(long seconds) {
        EventPublication publication = mock(EventPublication.class);
        when(publication.getPublicationDate()).thenReturn(Instant.now().minusSeconds(seconds));
        return publication;
    }

    @Nested
    @DisplayName("retryIncompleteEvents()")
    class RetryIncompleteEvents {

        @Test
        @DisplayName("발행 후 10~30초 사이의 미완료 이벤트만 재제출한다")
        void resubmitsOnlyWithinRetryWindow() {
            eventRetryManager.retryIncompleteEvents();
            verify(incompletePublications).resubmitIncompletePublications(predicateCaptor.capture());
            Predicate<EventPublication> predicate = predicateCaptor.getValue();

            EventPublication tooFresh = publicationAgedSeconds(5);
            EventPublication inWindow = publicationAgedSeconds(20);
            when(inWindow.getIdentifier()).thenReturn(UUID.randomUUID());
            EventPublication tooOld = publicationAgedSeconds(40);

            assertThat(predicate.test(tooFresh)).isFalse();
            assertThat(predicate.test(inWindow)).isTrue();
            assertThat(predicate.test(tooOld)).isFalse();
        }
    }

    @Nested
    @DisplayName("logDeadLetterEvents()")
    class LogDeadLetterEvents {

        @Test
        @DisplayName("30초 초과 미완료 이벤트를 데드 레터로 캡처하되 재제출은 하지 않는다")
        void capturesDeadLettersWithoutResubmitting() {
            eventRetryManager.logDeadLetterEvents();
            verify(incompletePublications).resubmitIncompletePublications(predicateCaptor.capture());
            Predicate<EventPublication> predicate = predicateCaptor.getValue();

            EventPublication deadLetter = publicationAgedSeconds(40);
            when(deadLetter.getIdentifier()).thenReturn(UUID.randomUUID());
            EventPublication inWindow = publicationAgedSeconds(20);

            assertThat(predicate.test(deadLetter)).isFalse();
            assertThat(predicate.test(inWindow)).isFalse();

            verify(deadLetter).getIdentifier();
            verify(inWindow, never()).getIdentifier();
        }
    }
}
