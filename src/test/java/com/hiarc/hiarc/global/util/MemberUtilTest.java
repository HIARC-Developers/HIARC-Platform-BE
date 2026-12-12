package com.hiarc.hiarc.global.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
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
    private MemberV3Repository memberV3Repository;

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
    @DisplayName("getCurrentMemberIdOrThrow() / getCurrentMemberOrThrow()")
    class OrThrow {

        @Test
        @DisplayName("미인증이면 401 JWT_TOKEN_MISSING")
        void unauthenticated_throwsUnauthorized() {
            assertThatThrownBy(() -> memberUtil.getCurrentMemberIdOrThrow())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("인증됐지만 회원 행이 없으면 404 MEMBER_NOT_FOUND")
        void authenticatedButRowMissing_throwsNotFound() {
            setAuthentication("42", true);
            when(memberV3Repository.findById(42L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberUtil.getCurrentMemberOrThrow())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("인증된 회원이면 그대로 반환한다")
        void authenticated_returnsMember() {
            MemberV3 member = MemberFixture.regular(42L);
            setAuthentication("42", true);
            when(memberV3Repository.findById(42L)).thenReturn(Optional.of(member));

            assertThat(memberUtil.getCurrentMemberOrThrow()).isSameAs(member);
        }
    }

    @Nested
    @DisplayName("validateLectureAccess() 분기")
    class ValidateLectureAccess {

        @Test
        @DisplayName("회원이 null이면 401 JWT_TOKEN_MISSING")
        void nullMember_unauthorized() {
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(1L));

            assertThatThrownBy(() -> memberUtil.validateLectureAccess(null, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("ADMIN이면 통과")
        void admin_allowed() {
            MemberV3 admin = MemberFixture.admin(1L);
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(2L));

            assertThatCode(() -> memberUtil.validateLectureAccess(admin, study)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("강사 본인이면 통과")
        void instructor_allowed() {
            MemberV3 instructor = MemberFixture.instructor(1L);
            Study study = StudyFixture.withInstructor(instructor);

            assertThatCode(() -> memberUtil.validateLectureAccess(instructor, study))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("수강생이면 통과")
        void student_allowed() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(2L));
            when(studentRepository.findByMemberAndStudy(member, study))
                    .thenReturn(Optional.of(Student.createStudent(member, study)));

            assertThatCode(() -> memberUtil.validateLectureAccess(member, study))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("강사도 수강생도 아니면 NOT_APPLIED_STUDY")
        void others_denied() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(2L));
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
        @DisplayName("회원이 null이면 401 JWT_TOKEN_MISSING")
        void nullMember_unauthorized() {
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(1L));

            assertThatThrownBy(() -> memberUtil.validateStudyAdmin(null, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("ADMIN이면 통과")
        void admin_allowed() {
            MemberV3 admin = MemberFixture.admin(1L);
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(2L));

            assertThatCode(() -> memberUtil.validateStudyAdmin(admin, study)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("REGULAR 강사 본인이면 통과")
        void regularInstructor_allowed() {
            MemberV3 instructor = MemberFixture.instructor(1L);
            Study study = StudyFixture.withInstructor(instructor);

            assertThatCode(() -> memberUtil.validateStudyAdmin(instructor, study))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("REGULAR이지만 강사가 아니면 FORBIDDEN")
        void regularNotInstructor_denied() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(2L));

            assertThatThrownBy(() -> memberUtil.validateStudyAdmin(member, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("ADMIN도 REGULAR도 아니면 FORBIDDEN")
        void associate_denied() {
            MemberV3 associate = MemberFixture.guest(1L); // GUEST (ADMIN/REGULAR 아님)
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(2L));

            assertThatThrownBy(() -> memberUtil.validateStudyAdmin(associate, study))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.FORBIDDEN);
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
        @DisplayName("ADMIN이 아니면 FORBIDDEN")
        void notAdmin_denied() {
            assertThatThrownBy(() -> memberUtil.validateAdmin(MemberFixture.regular(1L)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.FORBIDDEN);
        }
    }
}
