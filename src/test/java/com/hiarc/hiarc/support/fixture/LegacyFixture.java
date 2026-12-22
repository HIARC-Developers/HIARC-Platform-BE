package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 전환 전 회원({@link LegacyMember}) 테스트 픽스처.
 *
 * <p>읽기 전용 엔티티라 생성 경로가 없다. 운영에서는 #196 이전에 쌓인 행을 읽기만 하므로, 테스트는 보호 생성자로 만들고 필드를 리플렉션으로
 * 채운다. id 생성기도 없어 픽스처가 직접 번호를 매긴다(H2 에 그대로 persist 된다).
 */
public final class LegacyFixture {

    private static final AtomicLong ID_SEQ = new AtomicLong(1);

    private LegacyFixture() {}

    /** 구 정회원. 핸들은 {@code name_handle}, 학번은 id 기반이다. */
    public static LegacyMember member(String name) {
        return member(ID_SEQ.getAndIncrement(), name, name + "_handle", MemberRole.REGULAR);
    }

    public static LegacyMember member(Long id, String name, String handle, MemberRole memberRole) {
        LegacyMember member = BeanUtils.instantiateClass(LegacyMember.class);
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "name", name);
        ReflectionTestUtils.setField(member, "handle", handle);
        ReflectionTestUtils.setField(member, "email", name + "@legacy.test");
        ReflectionTestUtils.setField(member, "phoneAddress", "010-1111-1111");
        ReflectionTestUtils.setField(member, "studentId", "L" + String.format("%06d", id));
        ReflectionTestUtils.setField(member, "department", "컴퓨터공학과");
        ReflectionTestUtils.setField(member, "memberRole", memberRole);
        return member;
    }
}
