// WeeklyStatus.java (기존 Attendance 클래스를 리팩토링)
package com.hiarc.hiarc.domain.study.domain.vo;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.ArrayList;
import java.util.List;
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

    // 특정 주차의 상태를 업데이트
    public WeeklyStatus updateStatus(int week, boolean isActive) {
        if (week < 1 || week > 15) { // 스터디 최대 주차 수에 맞게 조정 가능
            throw new GeneralException(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        long mask = 1L << (week - 1);
        long newData = isActive ? (this.data | mask) : (this.data & ~mask);
        return new WeeklyStatus(newData);
    }

    // 특정 주차의 상태를 확인
    public boolean isActive(int week) {
        if (week < 1 || week > 15) {
            return false;
        }
        long mask = 1L << (week - 1);
        return (this.data & mask) != 0;
    }

    // 전체 주차 상태를 List<Boolean>으로 한 번에 반환
    public List<Boolean> getStatusAsList(int totalWeeks) {
        List<Boolean> statusList = new ArrayList<>();
        for (int i = 1; i <= totalWeeks; i++) {
            statusList.add(isActive(i));
        }
        return statusList;
    }

    public static WeeklyStatus create() {
        return new WeeklyStatus();
    }
}
