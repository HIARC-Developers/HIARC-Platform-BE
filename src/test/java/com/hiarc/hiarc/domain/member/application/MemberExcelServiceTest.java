package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * {@link MemberExcelService} 단위 테스트.
 *
 * <p>solved.ac 로그인만 하고 가입은 하지 않은 회원(신상 항목이 비어 있음)이 학기 명단에 있어도 엑셀이 만들어지는지 본다(#196).
 */
@ExtendWith(MockitoExtension.class)
class MemberExcelServiceTest {

    private static final long SEMESTER_ID = 1L;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @InjectMocks
    private MemberExcelService memberExcelService;

    @Test
    @DisplayName("가입 전 운영진도 신상 칸을 비운 채로 한 줄에 나온다")
    void guestAdminWithoutProfile() throws Exception {
        Semester semester = SemesterFixture.inProgress(SEMESTER_ID);
        MemberV3 guest = MemberV3.createGuestOf(new SolvedAcMemberInfo(1L, "tourist"));
        SemesterMemberV3 row = SemesterMemberV3.createAdminSemesterMember(semester, guest, AdminRole.PRESIDENT);
        when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
        when(semesterMemberV3Repository.findBySemesterOrderById(semester)).thenReturn(List.of(row));
        when(semesterMemberV3Repository.findByMember(guest)).thenReturn(List.of(row));
        when(studentRepository.findByMemberAndStudySemester(any(), any())).thenReturn(List.of());
        when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
        MockHttpServletResponse response = new MockHttpServletResponse();

        memberExcelService.downloadMembersBySemester(SEMESTER_ID, response);

        String csv = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv.lines()).hasSize(2);
        assertThat(csv).contains("\"tourist\"");
    }
}
