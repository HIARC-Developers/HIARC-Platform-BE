package com.hiarc.hiarc.global.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * {@link MemberUtil} 단위 테스트.
 *
 * <p>인증 컨텍스트(SecurityContextHolder)는 테스트마다 직접 구성/정리하고, 리포지토리는 Mockito 로 목킹한다.
 */
@ExtendWith(MockitoExtension.class)
class MemberUtilTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private StudentRepository studentRepository;

    @InjectMocks
    private MemberUtil memberUtil;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void setAuthentication(String name, boolean authenticated) {
        UsernamePasswordAuthenticationToken auth = authenticated
                ? new UsernamePasswordAuthenticationToken(name, null, List.of(new SimpleGrantedAuthority("ROLE_USER")))
                : new UsernamePasswordAuthenticationToken(name, null);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
    }

    @Nested
    @DisplayName("getCurrentMemberId() 실패 경로")
    class GetCurrentMemberId {

        @Test
        @DisplayName("인증 정보가 없으면 empty")
        void noAuthentication_empty() {
            SecurityContextHolder.clearContext();

            assertThat(memberUtil.getCurrentMemberId()).isEmpty();
        }

        @Test
        @DisplayName("인증되지 않은 토큰이면 empty")
        void notAuthenticated_empty() {
            setAuthentication("42", false);

            assertThat(memberUtil.getCurrentMemberId()).isEmpty();
        }

        @Test
        @DisplayName("anonymousUser이면 empty")
        void anonymousUser_empty() {
            setAuthentication("anonymousUser", true);

            assertThat(memberUtil.getCurrentMemberId()).isEmpty();
        }

        @Test
        @DisplayName("이름이 숫자가 아니면 empty")
        void nonNumericName_empty() {
            setAuthentication("not-a-number", true);

            assertThat(memberUtil.getCurrentMemberId()).isEmpty();
        }

        @Test
        @DisplayName("인증된 숫자 이름이면 해당 memberId")
        void authenticatedNumeric_returnsId() {
            setAuthentication("42", true);

            assertThat(memberUtil.getCurrentMemberId()).contains(42L);
        }
    }

    @Nested
    @DisplayName("validateLectureAccess() 분기")
    class ValidateLectureAccess {

        @Test
        @DisplayName("회원이 null이면 NOT_APPLIED_STUDY")
        void nullMember_denied() {
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(1L)).build();

            assertThatThrownBy(() -> memberUtil.validateLectureAccess(null, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.NOT_APPLIED_STUDY);
        }

        @Test
        @DisplayName("ADMIN이면 통과")
        void admin_allowed() {
            Member admin = MemberFixture.admin(1L);
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(2L)).build();

            assertThatCode(() -> memberUtil.validateLectureAccess(admin, study)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("강사 본인이면 통과")
        void instructor_allowed() {
            Member instructor = MemberFixture.instructor(1L);
            Study study = Study.builder().instructor(instructor).build();

            assertThatCode(() -> memberUtil.validateLectureAccess(instructor, study))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("수강생이면 통과")
        void student_allowed() {
            Member member = MemberFixture.regular(1L);
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(2L)).build();
            when(studentRepository.findByMemberAndStudy(member, study))
                    .thenReturn(Optional.of(Student.createStudent(member, study)));

            assertThatCode(() -> memberUtil.validateLectureAccess(member, study))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("강사도 수강생도 아니면 NOT_APPLIED_STUDY")
        void others_denied() {
            Member member = MemberFixture.regular(1L);
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(2L)).build();
            when(studentRepository.findByMemberAndStudy(member, study)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberUtil.validateLectureAccess(member, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.NOT_APPLIED_STUDY);
        }
    }

    @Nested
    @DisplayName("validateStudyAdmin() 분기")
    class ValidateStudyAdmin {

        @Test
        @DisplayName("회원이 null이면 ACCESS_DENIED")
        void nullMember_denied() {
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(1L)).build();

            assertThatThrownBy(() -> memberUtil.validateStudyAdmin(null, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ACCESS_DENIED);
        }

        @Test
        @DisplayName("ADMIN이면 통과")
        void admin_allowed() {
            Member admin = MemberFixture.admin(1L);
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(2L)).build();

            assertThatCode(() -> memberUtil.validateStudyAdmin(admin, study)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("REGULAR 강사 본인이면 통과")
        void regularInstructor_allowed() {
            Member instructor = MemberFixture.instructor(1L);
            Study study = Study.builder().instructor(instructor).build();

            assertThatCode(() -> memberUtil.validateStudyAdmin(instructor, study))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("REGULAR이지만 강사가 아니면 ACCESS_DENIED")
        void regularNotInstructor_denied() {
            Member member = MemberFixture.regular(1L);
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(2L)).build();

            assertThatThrownBy(() -> memberUtil.validateStudyAdmin(member, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ACCESS_DENIED);
        }

        @Test
        @DisplayName("ADMIN도 REGULAR도 아니면 ACCESS_DENIED")
        void associate_denied() {
            Member associate = MemberFixture.guest(1L); // GUEST (ADMIN/REGULAR 아님)
            Study study =
                    Study.builder().instructor(MemberFixture.instructor(2L)).build();

            assertThatThrownBy(() -> memberUtil.validateStudyAdmin(associate, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ACCESS_DENIED);
        }
    }

    @Nested
    @DisplayName("validateAdmin() 분기")
    class ValidateAdmin {

        @Test
        @DisplayName("ADMIN이면 통과")
        void admin_allowed() {
            assertThatCode(() -> memberUtil.validateAdmin(MemberFixture.admin(1L)))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("ADMIN이 아니면 ACCESS_DENIED")
        void notAdmin_denied() {
            assertThatThrownBy(() -> memberUtil.validateAdmin(MemberFixture.regular(1L)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ACCESS_DENIED);
        }
    }
}
