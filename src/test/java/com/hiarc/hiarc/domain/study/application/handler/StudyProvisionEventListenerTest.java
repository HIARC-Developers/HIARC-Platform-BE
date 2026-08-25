package com.hiarc.hiarc.domain.study.application.handler;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.study.application.StudyProvisionService;
import com.hiarc.hiarc.domain.study.domain.event.StudyProvisionRequestedEvent;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** {@link StudyProvisionEventListener} 단위 테스트. */
@ExtendWith(MockitoExtension.class)
class StudyProvisionEventListenerTest {

    @Mock
    private StudyProvisionService studyProvisionService;

    @InjectMocks
    private StudyProvisionEventListener listener;

    @Test
    @DisplayName("이벤트의 studyId 로 프로비저닝을 위임한다")
    void delegatesToProvisionService() {
        listener.handleStudyProvisionRequested(new StudyProvisionRequestedEvent(10L));

        verify(studyProvisionService).provision(10L);
    }

    @Test
    @DisplayName("같은 이벤트가 두 번 와도 그대로 두 번 위임한다 — full-sync 라 결과가 같다")
    void isIdempotentByDelegation() {
        listener.handleStudyProvisionRequested(new StudyProvisionRequestedEvent(10L));
        listener.handleStudyProvisionRequested(new StudyProvisionRequestedEvent(10L));

        verify(studyProvisionService, times(2)).provision(10L);
    }

    @Test
    @DisplayName("예외를 삼키지 않는다 — 던져야 event_publication 에 미완료로 남아 재시도된다")
    void doesNotSwallowExceptions() {
        doThrow(new GeneralException(ErrorStatus.LINEARSOLVE_API_ERROR))
                .when(studyProvisionService)
                .provision(10L);

        assertThatThrownBy(() -> listener.handleStudyProvisionRequested(new StudyProvisionRequestedEvent(10L)))
                .isInstanceOf(GeneralException.class);
    }
}
