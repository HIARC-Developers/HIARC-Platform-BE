package com.hiarc.hiarc.domain.semester.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterCreateRequest;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterCreateResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link AdminSemesterService} 단위 테스트.
 */
@ExtendWith(MockitoExtension.class)
class AdminSemesterServiceTest {

    @Mock
    private SemesterRepository semesterRepository;

    @InjectMocks
    private AdminSemesterService adminSemesterService;

    @Test
    @DisplayName("createSemester - 같은 연도·유형 학기가 이미 있으면 SEMESTER_ALREADY_EXISTS")
    void createSemester_alreadyExists() {
        when(semesterRepository.findBySemesterYearAndSemesterType(2026, SemesterType.FIRST))
                .thenReturn(Optional.of(Semester.createSemester(2026, SemesterType.FIRST)));

        assertThatThrownBy(
                        () -> adminSemesterService.createSemester(new SemesterCreateRequest(2026, SemesterType.FIRST)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.SEMESTER_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("createSemester - 과거 학기 생성 시 CLOSED 상태로 저장하고 id를 반환한다")
    void createSemester_pastBecomesClosed() {
        when(semesterRepository.findBySemesterYearAndSemesterType(2020, SemesterType.FIRST))
                .thenReturn(Optional.empty());
        when(semesterRepository.save(any(Semester.class))).thenReturn(SemesterFixture.closed(10L));

        SemesterCreateResponse response =
                adminSemesterService.createSemester(new SemesterCreateRequest(2020, SemesterType.FIRST));

        assertThat(response.semesterId()).isEqualTo(10L);
        ArgumentCaptor<Semester> captor = ArgumentCaptor.forClass(Semester.class);
        verify(semesterRepository).save(captor.capture());
        assertThat(captor.getValue().getSemesterStatus()).isEqualTo(ActiveStatus.CLOSED);
    }
}
