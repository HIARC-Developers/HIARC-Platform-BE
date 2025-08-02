package com.hiarc.hiarc.domain.common.role;

public enum MemberRole {
    GUEST, // 비회원 (google 로그인 완료 / signup 미완료)
    ASSOCIATE, // 준회원 (google 로그인 완료 / signup 완료)
    REGULAR, // 학회원 (학회 가입 완료)
    ADMIN // 관리자
}
