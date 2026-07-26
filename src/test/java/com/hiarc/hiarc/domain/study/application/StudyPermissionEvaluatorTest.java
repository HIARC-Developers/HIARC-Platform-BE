package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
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
 * {@link StudyPermissionEvaluator} 단위 테스트.
 *
 * <p>강사/수강생 권한 판단 분기를 Mockito 로 검증한다. Member/Semester 는 equals 가 identity 이므로 강사 일치 여부는 동일 인스턴스로 구성한다.
 */
@ExtendWith(MockitoExtension.class)
class StudyPermissionEvaluatorTest {

    private static final Long STUDY_ID = 100L;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private SemesterUtil semesterUtil;

    @InjectMocks
    private StudyPermissionEvaluator evaluator;

    @Nested
    @DisplayName("isInstructor()")
    class IsInstructor {

        @Test
        @DisplayName("로그인한 회원이 없으면 false")
        void noMember_false() {
            when(memberUtil.getCurrentMember()).thenReturn(Optional.empty());

            assertThat(evaluator.isInstructor(STUDY_ID)).isFalse();
        }

        @Test
        @DisplayName("ADMIN이면 스터디 조회 없이 true")
        void admin_true() {
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(MemberFixture.admin(1L)));

            assertThat(evaluator.isInstructor(STUDY_ID)).isTrue();
        }

        @Test
        @DisplayName("ADMIN이 아닌데 스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound_throws() {
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(MemberFixture.regular(1L)));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> evaluator.isInstructor(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("강사가 아니면 false")
        void notInstructor_false() {
            Member member = MemberFixture.regular(1L);
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(2L)).build();
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(member));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));

            assertThat(evaluator.isInstructor(STUDY_ID)).isFalse();
        }

        @Test
        @DisplayName("강사인데 현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void semesterNotFound_throws() {
            Member instructor = MemberFixture.instructor(1L);
            Study study = Study.builder()
                    .instructor(instructor)
                    .semester(Semester.createSemester(2025, SemesterType.FIRST))
                    .build();
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(instructor));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(semesterUtil.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> evaluator.isInstructor(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("강사이고 현재 학기가 스터디 학기와 같으면 true")
        void instructorInCurrentSemester_true() {
            Member instructor = MemberFixture.instructor(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            Study study =
                    Study.builder().instructor(instructor).semester(semester).build();
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(instructor));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(semesterUtil.getCurrentSemester()).thenReturn(Optional.of(semester));

            assertThat(evaluator.isInstructor(STUDY_ID)).isTrue();
        }

        @Test
        @DisplayName("강사이지만 현재 학기가 스터디 학기와 다르면 false")
        void instructorDifferentSemester_false() {
            Member instructor = MemberFixture.instructor(1L);
            Study study = Study.builder()
                    .instructor(instructor)
                    .semester(Semester.createSemester(2025, SemesterType.FIRST))
                    .build();
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(instructor));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(semesterUtil.getCurrentSemester())
                    .thenReturn(Optional.of(Semester.createSemester(2025, SemesterType.SECOND)));

            assertThat(evaluator.isInstructor(STUDY_ID)).isFalse();
        }
    }

    @Nested
    @DisplayName("isStudent()")
    class IsStudent {

        @Test
        @DisplayName("로그인한 회원이 없으면 false")
        void noMember_false() {
            when(memberUtil.getCurrentMember()).thenReturn(Optional.empty());

            assertThat(evaluator.isStudent(STUDY_ID)).isFalse();
        }

        @Test
        @DisplayName("수강생으로 등록되어 있으면 true")
        void registered_true() {
            Member member = MemberFixture.regular(1L);
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(member));
            when(studentRepository.existsByStudyIdAndMemberId(STUDY_ID, member.getId()))
                    .thenReturn(true);

            assertThat(evaluator.isStudent(STUDY_ID)).isTrue();
        }

        @Test
        @DisplayName("수강생이 아니면 false")
        void notRegistered_false() {
            Member member = MemberFixture.regular(1L);
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(member));
            when(studentRepository.existsByStudyIdAndMemberId(STUDY_ID, member.getId()))
                    .thenReturn(false);

            assertThat(evaluator.isStudent(STUDY_ID)).isFalse();
        }
    }
}
