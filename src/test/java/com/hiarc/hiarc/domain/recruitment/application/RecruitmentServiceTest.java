package com.hiarc.hiarc.domain.recruitment.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link RecruitmentService} 가드절 단위 테스트.
 */
@ExtendWith(MockitoExtension.class)
class RecruitmentServiceTest {

    private static final Long SEMESTER_ID = 1L;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private MemberV3Repository memberV3Repository;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private SemesterRepository semesterRepository;

    @InjectMocks
    private RecruitmentService recruitmentService;

    private final Semester semester = Semester.createSemester(2026, SemesterType.FIRST);

    @Nested
    @DisplayName("getApplicationInfo()")
    class GetApplicationInfo {

        @Test
        @DisplayName("모집중인 학기가 없으면 RECRUITMENT_SEMESTER_NOT_IN_PROGRESS")
        void noRecruitingSemester() {
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recruitmentService.getApplicationInfo())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS);
        }

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMember() {
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(semester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> recruitmentService.getApplicationInfo())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }
    }

    @Nested
    @DisplayName("readNotification()")
    class ReadNotification {

        @Test
        @DisplayName("학기가 없으면 SEMESTER_NOT_FOUND")
        void semesterNotFound() {
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(MemberFixture.regular(1L));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recruitmentService.readNotification(SEMESTER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("승인 상태가 아니면 RECRUITMENT_NOT_APPROVED")
        void notApproved() {
            MemberV3 member = MemberFixture.regular(1L);
            SemesterMemberV3 pending = SemesterMemberV3.createPendingSemesterMember(semester, member);
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(pending));

            assertThatThrownBy(() -> recruitmentService.readNotification(SEMESTER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_NOT_APPROVED);
        }
    }
}
