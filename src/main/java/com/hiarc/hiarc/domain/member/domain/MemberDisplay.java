package com.hiarc.hiarc.domain.member.domain;

/**
 * 콘텐츠(스터디, 수강생, 수상, 공지)에 붙은 사람을 화면에 보여 줄 때 쓰는 값.
 *
 * <p>콘텐츠 행은 새 회원({@link MemberV3})과 구 회원({@link LegacyMember})을 함께 가리킬 수 있다. #196 이후 만든 행은 새 회원을, 전환 전 행은 구
 * 회원만 가진다. 새 회원이 있으면 그쪽을 쓰고, 없으면 구 회원을 쓴다.
 *
 * <p>{@code memberId} 는 새 회원일 때만 채운다. 구 회원 번호로는 프로필을 열 수 없으므로 {@code null} 로 내려 프론트엔드가 링크를 걸지 않게 한다.
 * 둘 다 없으면 모든 값이 {@code null} 이다.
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
