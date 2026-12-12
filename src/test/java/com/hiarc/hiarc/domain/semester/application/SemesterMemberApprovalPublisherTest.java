package com.hiarc.hiarc.domain.semester.application;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link SemesterMemberApprovalPublisher} 단위 테스트 — 발행 판정만 본다. */
@ExtendWith(MockitoExtension.class)
class SemesterMemberApprovalPublisherTest {

    private static final Long SEMESTER_MEMBER_ID = 7L;
    private static final Long MEMBER_ID = 5L;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private SemesterMemberApprovalPublisher publisher;

    private static SemesterMemberV3 semesterMember(Semester semester, ApplicationStatus status, Long id) {
        MemberV3 member = MemberFixture.regular(MEMBER_ID);
        SemesterMemberV3 semesterMember = SemesterMemberV3.createPendingSemesterMember(semester, member);
        semesterMember.updateApplicationStatusOnly(status);
        if (id != null) {
            ReflectionTestUtils.setField(semesterMember, "id", id);
        }
        return semesterMember;
    }

    @Test
    @DisplayName("APPROVED 면 ID만 담은 이벤트를 발행한다")
    void publishesWhenApproved() {
        SemesterMemberV3 approved =
                semesterMember(SemesterFixture.inProgress(1L), ApplicationStatus.APPROVED, SEMESTER_MEMBER_ID);

        publisher.publishIfApproved(approved);

        verify(eventPublisher).publishEvent(new SemesterMemberApprovedEvent(SEMESTER_MEMBER_ID, MEMBER_ID));
    }

    @Test
    @DisplayName("현재 학기가 아니어도 발행한다 — 승인 이벤트에는 학기 가드가 없다")
    void publishesRegardlessOfSemester() {
        SemesterMemberV3 approvedInClosedSemester =
                semesterMember(SemesterFixture.closed(2L), ApplicationStatus.APPROVED, SEMESTER_MEMBER_ID);

        publisher.publishIfApproved(approvedInClosedSemester);

        verify(eventPublisher).publishEvent(new SemesterMemberApprovedEvent(SEMESTER_MEMBER_ID, MEMBER_ID));
    }

    @Test
    @DisplayName("PENDING_APPROVAL 이면 발행하지 않는다")
    void doesNotPublishWhenPending() {
        publisher.publishIfApproved(
                semesterMember(SemesterFixture.inProgress(1L), ApplicationStatus.PENDING_APPROVAL, SEMESTER_MEMBER_ID));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("REJECTED 면 발행하지 않는다 — 승인이 되돌려진 경우다")
    void doesNotPublishWhenRejected() {
        publisher.publishIfApproved(
                semesterMember(SemesterFixture.inProgress(1L), ApplicationStatus.REJECTED, SEMESTER_MEMBER_ID));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("save 전이라 id 가 null 이면 발행하지 않는다 — 발행 실패가 승인 트랜잭션을 깨면 안 된다")
    void doesNotPublishBeforeSave() {
        publisher.publishIfApproved(semesterMember(SemesterFixture.inProgress(1L), ApplicationStatus.APPROVED, null));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("null 을 넘겨도 조용히 반환한다")
    void ignoresNull() {
        publisher.publishIfApproved(null);

        verifyNoInteractions(eventPublisher);
    }
}
