package com.hiarc.hiarc.domain.semester.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link SemesterService} 단위 테스트.
 */
@ExtendWith(MockitoExtension.class)
class SemesterServiceTest {

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterUtil semesterUtil;

    @InjectMocks
    private SemesterService semesterService;

    @Test
    @DisplayName("getCurrentSemesterInfo - 현재 학기가 없으면 CURRENT_SEMESTER_NOT_FOUND")
    void currentSemesterInfo_notFound() {
        when(semesterUtil.getCurrentSemester()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> semesterService.getCurrentSemesterInfo())
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.CURRENT_SEMESTER_NOT_FOUND);
    }

    @Test
    @DisplayName("getAllSemesters - 학기가 없으면 빈 목록을 반환한다")
    void getAllSemesters_empty() {
        when(semesterRepository.findAll()).thenReturn(List.of());

        assertThat(semesterService.getAllSemesters()).isEmpty();
    }
}
