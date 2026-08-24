package com.hiarc.hiarc.domain.study.application.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyGroup;
import com.hiarc.hiarc.global.linearsolve.dto.StudyGroupPayload;
import com.hiarc.hiarc.global.linearsolve.dto.StudyMemberPayload;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link StudyRosterAssembler} 단위 테스트.
 *
 * <p>full-sync 라 <b>누락·중복이 곧 스터디원 제외·오배정</b>이다. 그래서 "전원이 정확히 한 번씩 들어갔는가" 를 매 케이스에서 확인한다.
 */
class StudyRosterAssemblerTest {

    private static final Long STUDY_ID = 10L;
    private static final Long INSTRUCTOR_ID = 1L;

    private Member instructor;
    private Study study;

    @BeforeEach
    void setUp() {
        instructor = MemberFixture.instructor(INSTRUCTOR_ID);
        ReflectionTestUtils.setField(instructor, "linearSolveHandle", "instructor_handle");
        study = StudyFixture.publicWithId(STUDY_ID, instructor);
    }

    private Member memberWithHandle(Long id, String handle) {
        Member member = MemberFixture.regular(id, handle);
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    private Student student(Member member, StudyGroup group) {
        Student created = Student.createStudent(member, study);
        if (group != null) {
            created.updateStudentGroup(group);
        }
        return created;
    }

    private StudyGroup group(Long id, String name) {
        StudyGroup created = StudyGroup.createStudyGroup(name, study);
        ReflectionTestUtils.setField(created, "id", id);
        return created;
    }

    /** 결과 전체의 핸들을 순서대로 모은다 — 누락·중복 검증용. */
    private static List<String> allHandles(List<StudyGroupPayload> payloads) {
        List<String> handles = new ArrayList<>();
        payloads.forEach(payload -> payload.members().forEach(member -> handles.add(member.handle())));
        return handles;
    }

    private static StudyGroupPayload groupWithExternalId(List<StudyGroupPayload> payloads, String externalId) {
        return payloads.stream()
                .filter(payload -> payload.externalId().equals(externalId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("조를 찾지 못했다: " + externalId));
    }

    @Nested
    @DisplayName("① 조가 편성된 스터디")
    class WithGroups {

        @Test
        @DisplayName("조마다 조 페이로드를 만들고 external_id 는 조 id 다")
        void mapsEachGroup() {
            StudyGroup groupA = group(100L, "A조");
            StudyGroup groupB = group(200L, "B조");
            List<Student> students = List.of(
                    student(memberWithHandle(2L, "alice"), groupA),
                    student(memberWithHandle(3L, "bob"), groupB),
                    student(memberWithHandle(4L, "carol"), groupB));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA, groupB));

            assertThat(payloads).hasSize(2);
            assertThat(groupWithExternalId(payloads, "100").title()).isEqualTo("A조");
            assertThat(groupWithExternalId(payloads, "100").members())
                    .extracting(StudyMemberPayload::handle)
                    .containsExactly("alice");
            assertThat(groupWithExternalId(payloads, "200").members())
                    .extracting(StudyMemberPayload::handle)
                    .containsExactly("bob", "carol");
            assertThat(allHandles(payloads)).containsExactlyInAnyOrder("alice", "bob", "carol");
        }

        @Test
        @DisplayName("조원이 없는 조도 빈 조로 보낸다 — 빼면 LinearSolve 쪽 조가 남아 편성이 갈라진다")
        void keepsEmptyGroups() {
            StudyGroup groupA = group(100L, "A조");
            StudyGroup empty = group(200L, "빈조");
            List<Student> students = List.of(student(memberWithHandle(2L, "alice"), groupA));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA, empty));

            assertThat(payloads).hasSize(2);
            assertThat(groupWithExternalId(payloads, "200").members()).isEmpty();
        }
    }

    @Nested
    @DisplayName("② 조가 없는 스터디")
    class WithoutGroups {

        @Test
        @DisplayName("전원을 스터디 이름의 단일 기본 조에 담는다")
        void singleDefaultGroup() {
            List<Student> students =
                    List.of(student(memberWithHandle(2L, "alice"), null), student(memberWithHandle(3L, "bob"), null));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of());

            assertThat(payloads).hasSize(1);
            assertThat(payloads.getFirst().externalId()).isEqualTo("study-10");
            assertThat(payloads.getFirst().title()).isEqualTo(study.getName());
            assertThat(allHandles(payloads)).containsExactly("alice", "bob");
        }

        @Test
        @DisplayName("조가 없으면 미배정 조를 따로 만들지 않는다 — 그러면 스터디 이름이 사라진다")
        void doesNotCreateUnassignedGroup() {
            List<Student> students = List.of(student(memberWithHandle(2L, "alice"), null));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of());

            assertThat(payloads).hasSize(1);
            assertThat(payloads.getFirst().externalId()).doesNotContain("unassigned");
        }

        @Test
        @DisplayName("스터디원이 아무도 없으면 빈 조 하나를 보낸다")
        void emptyStudyStillSendsGroup() {
            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, List.of(), List.of());

            assertThat(payloads).hasSize(1);
            assertThat(payloads.getFirst().members()).isEmpty();
        }
    }

    @Nested
    @DisplayName("③④ 미배정 스터디원 — 주 경로다 (실측 72%)")
    class Unassigned {

        @Test
        @DisplayName("조는 있는데 배정되지 않은 스터디원이 다수면 미배정 조로 묶인다")
        void manyUnassignedAreGrouped() {
            StudyGroup groupA = group(100L, "A조");
            List<Student> students = List.of(
                    student(memberWithHandle(2L, "alice"), null),
                    student(memberWithHandle(3L, "bob"), null),
                    student(memberWithHandle(4L, "carol"), null));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA));

            StudyGroupPayload unassigned = groupWithExternalId(payloads, "study-10-unassigned");
            assertThat(unassigned.title()).isEqualTo("미배정");
            assertThat(unassigned.members())
                    .extracting(StudyMemberPayload::handle)
                    .containsExactly("alice", "bob", "carol");
            assertThat(allHandles(payloads)).containsExactlyInAnyOrder("alice", "bob", "carol");
        }

        @Test
        @DisplayName("배정된 스터디원과 미배정 스터디원이 섞여 있어도 전원이 정확히 한 번씩 들어간다")
        void mixedAssignmentKeepsEveryone() {
            StudyGroup groupA = group(100L, "A조");
            StudyGroup groupB = group(200L, "B조");
            List<Student> students = List.of(
                    student(memberWithHandle(2L, "alice"), groupA),
                    student(memberWithHandle(3L, "bob"), null),
                    student(memberWithHandle(4L, "carol"), groupB),
                    student(memberWithHandle(5L, "dave"), null),
                    student(memberWithHandle(6L, "erin"), groupA));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA, groupB));

            assertThat(payloads).hasSize(3);
            assertThat(groupWithExternalId(payloads, "100").members())
                    .extracting(StudyMemberPayload::handle)
                    .containsExactly("alice", "erin");
            assertThat(groupWithExternalId(payloads, "200").members())
                    .extracting(StudyMemberPayload::handle)
                    .containsExactly("carol");
            assertThat(groupWithExternalId(payloads, "study-10-unassigned").members())
                    .extracting(StudyMemberPayload::handle)
                    .containsExactly("bob", "dave");
            assertThat(allHandles(payloads)).containsExactlyInAnyOrder("alice", "bob", "carol", "dave", "erin");
        }

        @Test
        @DisplayName("미배정이 없으면 미배정 조를 만들지 않는다")
        void noUnassignedGroupWhenEveryoneAssigned() {
            StudyGroup groupA = group(100L, "A조");
            List<Student> students = List.of(student(memberWithHandle(2L, "alice"), groupA));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA));

            assertThat(payloads).hasSize(1);
            assertThat(payloads.getFirst().externalId()).isEqualTo("100");
        }

        @Test
        @DisplayName("이 스터디에 속하지 않은 조를 가리키는 스터디원도 조용히 사라지지 않고 미배정으로 간다")
        void studentInForeignGroupFallsBackToUnassigned() {
            StudyGroup groupA = group(100L, "A조");
            StudyGroup foreign = group(999L, "다른 스터디 조");
            List<Student> students = List.of(
                    student(memberWithHandle(2L, "alice"), groupA), student(memberWithHandle(3L, "bob"), foreign));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA));

            assertThat(groupWithExternalId(payloads, "study-10-unassigned").members())
                    .extracting(StudyMemberPayload::handle)
                    .containsExactly("bob");
            assertThat(allHandles(payloads)).containsExactlyInAnyOrder("alice", "bob");
        }
    }

    @Nested
    @DisplayName("⑤ role 매핑")
    class RoleMapping {

        @Test
        @DisplayName("스터디 강사와 같은 회원이면 leader, 나머지는 member")
        void instructorIsLeader() {
            StudyGroup groupA = group(100L, "A조");
            List<Student> students =
                    List.of(student(instructor, groupA), student(memberWithHandle(2L, "alice"), groupA));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA));

            assertThat(groupWithExternalId(payloads, "100").members())
                    .containsExactly(
                            StudyMemberPayload.leader("instructor_handle"), StudyMemberPayload.member("alice"));
        }

        @Test
        @DisplayName("강사가 미배정이어도 leader 다")
        void instructorIsLeaderEvenWhenUnassigned() {
            StudyGroup groupA = group(100L, "A조");
            List<Student> students = List.of(student(instructor, null));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA));

            assertThat(groupWithExternalId(payloads, "study-10-unassigned").members())
                    .containsExactly(StudyMemberPayload.leader("instructor_handle"));
        }

        @Test
        @DisplayName("강사가 없는 스터디에서는 전원 member 다")
        void noInstructorMeansAllMembers() {
            Study noInstructor = StudyFixture.publicWithId(STUDY_ID, null);
            Student only = Student.createStudent(memberWithHandle(2L, "alice"), noInstructor);

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(noInstructor, List.of(only), List.of());

            assertThat(payloads.getFirst().members()).containsExactly(StudyMemberPayload.member("alice"));
        }
    }

    @Nested
    @DisplayName("⑥ 보낼 수 없는 핸들 제외")
    class MissingHandle {

        @Test
        @DisplayName("V14 가 접두사를 붙인 레거시 Google 핸들은 뺀다 — 보내면 요청 전체가 거부된다")
        void legacyGooglePrefixedHandleIsExcluded() {
            List<Student> students = List.of(
                    student(memberWithHandle(2L, "alice"), null),
                    student(memberWithHandle(3L, "[GOOGLE]bob"), null),
                    student(memberWithHandle(4L, "[google]carol"), null));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of());

            assertThat(allHandles(payloads))
                    .as("대괄호가 섞인 핸들이 하나라도 남으면 POST /studies/ 가 통째로 실패한다")
                    .containsExactly("alice");
        }

        @Test
        @DisplayName("핸들이 null 이면 명단에서 뺀다")
        void nullHandleIsExcluded() {
            List<Student> students =
                    List.of(student(memberWithHandle(2L, "alice"), null), student(memberWithHandle(3L, null), null));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of());

            assertThat(allHandles(payloads)).containsExactly("alice");
        }

        @Test
        @DisplayName("핸들이 공백 문자열이어도 뺀다")
        void blankHandleIsExcluded() {
            List<Student> students =
                    List.of(student(memberWithHandle(2L, "alice"), null), student(memberWithHandle(3L, "   "), null));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of());

            assertThat(allHandles(payloads)).containsExactly("alice");
        }

        @Test
        @DisplayName("제외돼도 조 자체는 남는다")
        void groupSurvivesWhenAllMembersExcluded() {
            StudyGroup groupA = group(100L, "A조");
            List<Student> students = List.of(student(memberWithHandle(2L, null), groupA));

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA));

            assertThat(payloads).hasSize(1);
            assertThat(payloads.getFirst().members()).isEmpty();
        }
    }

    @Nested
    @DisplayName("⑦ full-sync 안전성 — 누락·중복 없음")
    class FullSyncSafety {

        @Test
        @DisplayName("실측 분포(72% 미배정)를 흉내 낸 규모에서도 전원이 정확히 한 번씩 들어간다")
        void everyoneAppearsExactlyOnceAtScale() {
            StudyGroup groupA = group(100L, "A조");
            StudyGroup groupB = group(200L, "B조");
            List<Student> students = new ArrayList<>();
            List<String> expected = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                String handle = "member" + i;
                expected.add(handle);
                // 실측과 같은 비율로 대다수를 미배정으로 둔다.
                StudyGroup assigned = i % 4 == 0 ? (i % 8 == 0 ? groupA : groupB) : null;
                students.add(student(memberWithHandle((long) (i + 10), handle), assigned));
            }

            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, students, List.of(groupA, groupB));

            assertThat(allHandles(payloads)).hasSize(expected.size()).containsExactlyInAnyOrderElementsOf(expected);
        }

        @Test
        @DisplayName("null 입력을 빈 목록으로 취급한다")
        void nullInputsAreTreatedAsEmpty() {
            List<StudyGroupPayload> payloads = StudyRosterAssembler.assemble(study, null, null);

            assertThat(payloads).hasSize(1);
            assertThat(payloads.getFirst().members()).isEmpty();
        }
    }
}
