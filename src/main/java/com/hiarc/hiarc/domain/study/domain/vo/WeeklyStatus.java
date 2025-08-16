// WeeklyStatus.java (기존 Attendance 클래스를 리팩토링)
package com.hiarc.hiarc.domain.study.domain.vo;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WeeklyStatus {

    @Column(name = "data") // 이 이름은 @AttributeOverride로 덮어쓸 것이므로 기본 이름으로 둡니다.
    private long data = 0L;

    private WeeklyStatus(long data) {
        this.data = data;
    }

    // '활성화된' 횟수 (출석 횟수, 과제 제출 횟수 등 범용적으로 사용)
    public int getActiveCount() {
        return Long.bitCount(this.data);
    }

    // 특정 라운드의 상태를 업데이트
    public WeeklyStatus updateStatus(int round, boolean isActive) {
        if (round < 1 || round > 30) { // 스터디 최대 라운드 수를 30으로 확장
            throw new GeneralException(ErrorStatus.OUT_OF_RANGE_WEEK); // 에러 코드는 기존 유지, 메시지는 "정상적인 회차가 아닙니다"
        }

        long mask = 1L << (round - 1);
        long newData = isActive ? (this.data | mask) : (this.data & ~mask);
        return new WeeklyStatus(newData);
    }

    // 특정 라운드의 상태를 확인
    public boolean isActive(int round) {
        if (round < 1 || round > 30) {
            return false;
        }
        long mask = 1L << (round - 1);
        return (this.data & mask) != 0;
    }

    // 전체 라운드 상태를 List<Boolean>으로 한 번에 반환
    public List<Boolean> getStatusAsList(int totalRounds) {
        List<Boolean> statusList = new ArrayList<>();
        for (int i = 1; i <= totalRounds; i++) {
            statusList.add(isActive(i));
        }
        return statusList;
    }

    public static WeeklyStatus create() {
        return new WeeklyStatus();
    }

    public Map<Integer, Boolean> getStatusAsMap(List<Integer> allRounds) {
        Map<Integer, Boolean> statusMap = new HashMap<>();
        for (Integer round : allRounds) {
            // 기존에 구현된 isActive 메소드를 재활용하여 각 회차의 비트가 활성화되어 있는지 확인
            statusMap.put(round, this.isActive(round));
        }
        return statusMap;
    }
}
