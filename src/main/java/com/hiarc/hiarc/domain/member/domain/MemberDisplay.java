package com.hiarc.hiarc.domain.member.domain;

/**
 * 스터디·수강생·수상·공지에 붙은 사람의 표시용 값. 전환 전 콘텐츠에는 새 회원이 없어 구 회원({@link LegacyMember})으로 표시.
 * 구 회원 번호로는 프로필을 열 수 없으므로, {@code memberId} 를 null 로 내려 프론트가 링크를 걸지 않도록 처리
 */
public record MemberDisplay(
        Long memberId,
        String name,
        String handle,
        String studentId,
        String phoneAddress,
        String email,
        String department) {

    private static final MemberDisplay EMPTY = new MemberDisplay(null, null, null, null, null, null, null);

    public static MemberDisplay of(MemberV3 member, LegacyMember legacy) {
        if (member != null) {
            return new MemberDisplay(
                    member.getId(),
                    member.getName(),
                    member.getHandle(),
                    member.getStudentId(),
                    member.getPhoneAddress(),
                    member.getEmail(),
                    member.getDepartment());
        }
        if (legacy != null) {
            return new MemberDisplay(
                    null,
                    legacy.getName(),
                    legacy.getHandle(),
                    legacy.getStudentId(),
                    legacy.getPhoneAddress(),
                    legacy.getEmail(),
                    legacy.getDepartment());
        }
        return EMPTY;
    }
}
