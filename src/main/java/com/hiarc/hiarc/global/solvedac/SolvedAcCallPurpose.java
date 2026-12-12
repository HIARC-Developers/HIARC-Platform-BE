package com.hiarc.hiarc.global.solvedac;

/**
 * solved.ac 호출의 목적. 로컬 리미터가 목적마다 다른 규칙으로 예산을 내준다.
 */
public enum SolvedAcCallPurpose {

    /**
     * 사람이 응답을 기다리는 호출(로그인 등). 잔량이 1유닛 이상이면 통과한다. 모자라면 필요한 대기가 2초 이내일 때만 기다렸다가 통과하고, 2초를 넘으면
     * 기다리지 않고 바로 실패한다. 배치가 남겨 둔 reserve 도 쓸 수 있다.
     */
    INTERACTIVE,

    /**
     * 레이팅 큐처럼 사람이 기다리지 않는 호출. 쓰고 난 뒤에도 reserve 이상이 남고 배치 슬롯이 열렸을 때만 통과한다. 슬롯 한 칸보다 오래 기다려야 하면
     * 바로 실패한다.
     */
    BATCH
}
