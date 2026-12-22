package com.hiarc.hiarc.global.solvedac;

/** 사용자 토큰이 대표하는 solved.ac 계정. {@code id} 는 바뀌지 않고 {@code handle} 은 변경 가능 */
public record SolvedAcAccount(long id, String handle) {}
