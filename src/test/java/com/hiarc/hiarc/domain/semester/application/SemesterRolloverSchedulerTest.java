package com.hiarc.hiarc.domain.semester.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.application.MemberSchedulerService;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterClosedEvent;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterStartedEvent;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/** {@link SemesterRolloverScheduler} 단위 테스트 — 상태 전이·이벤트 발행·과도기 동기 호출을 검증한다. */
@ExtendWith(MockitoExtension.class)
class SemesterRolloverSchedulerTest {

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private MemberSchedulerService memberSchedulerService;

    @InjectMocks
    private SemesterRolloverScheduler scheduler;

    @Captor
    private ArgumentCaptor<Object> eventCaptor;

    @Test
    @DisplayName("현재 학기가 없으면 아무것도 하지 않는다")
    void noCurrentSemester_skips() {
        when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

        scheduler.rolloverSemester();

        verifyNoInteractions(eventPublisher, memberSchedulerService, semesterRepository);
    }

    @Test
    @DisplayName("현재 학기를 닫고 준비중인 다음 학기를 시작하며 이벤트 2건을 발행한다")
    void rollover_closesCurrentAndStartsNext() {
        Semester current = SemesterFixture.inProgress(1L);
        Semester next = SemesterFixture.preparing(2L);
        when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterQueryService.findNextSemester(current)).thenReturn(Optional.of(next));

        scheduler.rolloverSemester();

        assertThat(current.getSemesterStatus()).isEqualTo(ActiveStatus.CLOSED);
        assertThat(next.getSemesterStatus()).isEqualTo(ActiveStatus.IN_PROGRESS);
        verify(eventPublisher, times(2)).publishEvent(eventCaptor.capture());
        List<Object> events = eventCaptor.getAllValues();
        assertThat(events.get(0)).isEqualTo(new SemesterClosedEvent(1L));
        assertThat(events.get(1)).isEqualTo(new SemesterStartedEvent(2L));
        verify(memberSchedulerService).updateMemberRoles();
    }

    @Test
    @DisplayName("다음 학기가 없으면 생성·저장 후 시작한다")
    void rollover_createsNextWhenMissing() {
        Semester current = SemesterFixture.inProgress(1L);
        Semester created = SemesterFixture.preparing(2L);
        when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterQueryService.findNextSemester(current)).thenReturn(Optional.empty());
        when(semesterRepository.save(any(Semester.class))).thenReturn(created);

        scheduler.rolloverSemester();

        verify(semesterRepository).save(any(Semester.class));
        assertThat(created.getSemesterStatus()).isEqualTo(ActiveStatus.IN_PROGRESS);
        verify(eventPublisher, times(2)).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getAllValues().get(1)).isEqualTo(new SemesterStartedEvent(2L));
    }

    @Test
    @DisplayName("다음 학기가 PREPARING이 아니면 시작하지 않고 SemesterStartedEvent도 발행하지 않는다")
    void rollover_skipsStartWhenNextNotPreparing() {
        Semester current = SemesterFixture.inProgress(1L);
        Semester next = SemesterFixture.closed(2L);
        when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterQueryService.findNextSemester(current)).thenReturn(Optional.of(next));

        scheduler.rolloverSemester();

        assertThat(next.getSemesterStatus()).isEqualTo(ActiveStatus.CLOSED);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isEqualTo(new SemesterClosedEvent(1L));
        verify(eventPublisher, never()).publishEvent(any(SemesterStartedEvent.class));
        verify(memberSchedulerService).updateMemberRoles();
    }
}
