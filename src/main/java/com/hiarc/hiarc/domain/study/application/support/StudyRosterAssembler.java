package com.hiarc.hiarc.domain.study.application.support;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyGroup;
import com.hiarc.hiarc.global.linearsolve.dto.StudyGroupPayload;
import com.hiarc.hiarc.global.linearsolve.dto.StudyMemberPayload;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveHandles;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

/**
 * 스터디의 조·스터디원을 LinearSolve 명단({@link StudyGroupPayload})으로 옮긴다.
 *
 * <p><b>왜 순수 함수인가.</b> {@code PUT /studies/{id}/members} 는 <b>full-sync</b> 다 — 보낸 명단이 최종 상태가 되고
 * 빠진 사람은 스터디에서 제외된다. 즉 이 클래스의 누락 하나가 곧 스터디원 제외다. 리포지토리·외부 호출을 섞지 않고 입력만으로
 * 결과가 정해지게 두는 편이 테스트로 조이기 쉽다.
 *
 * <p><b>미배정 스터디원이 주 경로다.</b> 조에 배정되지 않은 {@code Student} 를 예외 취급하면 안 된다 — 로컬 dev 사본 실측상
 * 211명 중 151명(72%)이 미배정이다. 이들을 "미배정" 조로 묶지 않으면 full-sync 가 스터디원 대다수를 제외시킨다(부록 A D33).
 */
@Slf4j
public final class StudyRosterAssembler {

    /** 조 개념이 없는 스터디를 담을 단일 기본 조의 {@code external_id} 접두사. */
    private static final String DEFAULT_GROUP_PREFIX = "study-";

    /** 조에 배정되지 않은 스터디원을 담을 조의 {@code external_id} 접미사. */
    private static final String UNASSIGNED_GROUP_SUFFIX = "-unassigned";

    private static final String UNASSIGNED_GROUP_TITLE = "미배정";

    private StudyRosterAssembler() {}

    /**
     * 명단을 조립한다.
     *
     * <ul>
     *   <li>조가 있는 스터디 → {@link StudyGroup} 마다 조 1개. 조원이 없는 조도 <b>빈 조로 보낸다</b> — 빼면 LinearSolve 쪽 조가
     *       그대로 남아 우리 편성과 갈라진다
     *   <li>조가 없는 스터디 → 스터디 이름을 단 단일 기본 조
     *   <li>어느 쪽이든 {@code studyGroup == null} 인 스터디원은 "미배정" 조로 묶는다
     *   <li>핸들이 없는(null·공백) 스터디원은 명단에서 빠지고 {@code warn} 으로 남는다 — LinearSolve 는 핸들로만 사람을 찾는다
     * </ul>
     *
     * @param students 이 스터디의 전체 스터디원. <b>부분 목록을 넘기면 안 된다</b> — full-sync 라 빠진 사람이 제외된다
     * @param groups 이 스터디의 전체 조. 비어 있으면 단일 기본 조 경로를 탄다
     */
    public static List<StudyGroupPayload> assemble(Study study, List<Student> students, List<StudyGroup> groups) {
        List<Student> roster = students == null ? List.of() : students;
        List<StudyGroup> studyGroups = groups == null ? List.of() : groups;

        return studyGroups.isEmpty()
                ? assembleAsSingleGroup(study, roster)
                : assembleByGroups(study, roster, studyGroups);
    }

    /** 조가 편성된 스터디 — 조별로 나누고, 어디에도 속하지 않은 스터디원은 미배정 조로 모은다. */
    private static List<StudyGroupPayload> assembleByGroups(
            Study study, List<Student> students, List<StudyGroup> groups) {
        // 조원이 0명인 조도 결과에 남아야 하므로 조 목록으로 먼저 버킷을 만들어 둔다.
        Map<Long, List<StudyMemberPayload>> membersByGroupId = new LinkedHashMap<>();
        Map<Long, StudyGroup> groupById = new LinkedHashMap<>();
        for (StudyGroup group : groups) {
            membersByGroupId.put(group.getId(), new ArrayList<>());
            groupById.put(group.getId(), group);
        }

        List<StudyMemberPayload> unassigned = new ArrayList<>();
        for (Student student : students) {
            StudyMemberPayload payload = toMemberPayload(study, student);
            if (payload == null) {
                continue;
            }
            StudyGroup group = student.getStudyGroup();
            List<StudyMemberPayload> bucket = group == null ? null : membersByGroupId.get(group.getId());
            // 스터디원이 이 스터디에 속하지 않은 조를 가리키는 경우도 미배정으로 흘린다 — 조용히 사라지는 것보다 낫다.
            if (bucket == null) {
                unassigned.add(payload);
            } else {
                bucket.add(payload);
            }
        }

        List<StudyGroupPayload> payloads = new ArrayList<>();
        membersByGroupId.forEach((groupId, members) -> payloads.add(new StudyGroupPayload(
                String.valueOf(groupId), groupById.get(groupId).getName(), List.copyOf(members))));

        if (!unassigned.isEmpty()) {
            payloads.add(new StudyGroupPayload(
                    unassignedGroupExternalId(study), UNASSIGNED_GROUP_TITLE, List.copyOf(unassigned)));
        }
        return List.copyOf(payloads);
    }

    /**
     * 조가 없는 스터디 — 전원을 스터디 이름의 단일 조에 담는다.
     *
     * <p>이 경로에서는 전원이 {@code studyGroup == null} 이므로 미배정 조를 따로 만들지 않는다. 그러면 "미배정" 이라는 이름의
     * 조 하나만 생겨 LinearSolve 화면에서 스터디 이름이 사라진다.
     */
    private static List<StudyGroupPayload> assembleAsSingleGroup(Study study, List<Student> students) {
        List<StudyMemberPayload> members = new ArrayList<>();
        for (Student student : students) {
            StudyMemberPayload payload = toMemberPayload(study, student);
            if (payload != null) {
                members.add(payload);
            }
        }
        return List.of(new StudyGroupPayload(defaultGroupExternalId(study), study.getName(), List.copyOf(members)));
    }

    /**
     * 파트너 API 로 보낼 수 없는 핸들이면 {@code null} — 호출부가 걸러 낸다.
     *
     * <p>두 경우다: 핸들이 아예 없는 회원(OIDC 이전 계정 등)과, V14 가 접두사를 붙인 레거시 Google 회원
     * ({@link LinearSolveHandles}). 후자를 보내면 대괄호 때문에 요청 형식 검증에서 걸려 <b>스터디 생성 요청 전체가
     * 거부된다.</b>
     */
    private static StudyMemberPayload toMemberPayload(Study study, Student student) {
        Member member = student.getMember();
        String handle = member == null ? null : member.getLinearSolveHandle();
        if (!StringUtils.hasText(handle)) {
            log.warn(
                    "LinearSolve 핸들이 없어 스터디 명단에서 제외한다. studyId={}, studentId={}, memberId={}",
                    study.getId(),
                    student.getId(),
                    member == null ? null : member.getId());
            return null;
        }
        if (LinearSolveHandles.isLegacyGooglePrefixed(handle)) {
            log.warn(
                    "레거시 Google 접두사 핸들이라 스터디 명단에서 제외한다. studyId={}, studentId={}, memberId={}",
                    study.getId(),
                    student.getId(),
                    member.getId());
            return null;
        }
        return isInstructor(study, member) ? StudyMemberPayload.leader(handle) : StudyMemberPayload.member(handle);
    }

    /**
     * {@code leader} 는 스터디 강사에게만 붙인다(부록 A D34).
     *
     * <p>{@code StudyRole} enum 이 선언돼 있지만 어디에서도 쓰이지 않아 조장 개념이 도메인에 없다. 없는 개념을 여기서 지어내지 않는다.
     */
    private static boolean isInstructor(Study study, Member member) {
        Member instructor = study.getInstructor();
        if (instructor == null || member == null) {
            return false;
        }
        // 영속 상태에 따라 프록시·별개 인스턴스일 수 있어 id 로 비교한다.
        return instructor.getId() != null && instructor.getId().equals(member.getId());
    }

    private static String defaultGroupExternalId(Study study) {
        return DEFAULT_GROUP_PREFIX + study.getId();
    }

    private static String unassignedGroupExternalId(Study study) {
        return DEFAULT_GROUP_PREFIX + study.getId() + UNASSIGNED_GROUP_SUFFIX;
    }
}
