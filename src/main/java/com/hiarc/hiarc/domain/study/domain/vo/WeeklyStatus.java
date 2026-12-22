package com.hiarc.hiarc.domain.study.domain.vo;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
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

    @Column(name = "data") // 실제 컬럼명은 @AttributeOverride 로 지정
    private long data = 0L;

    public int getActiveCount() {
        return Long.bitCount(this.data);
    }

    public void updateStatus(int round, boolean isActive) {
        if (round < 1 || round > 30) {
            throw new GeneralException(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        long mask = 1L << round;
        this.data = isActive ? (this.data | mask) : (this.data & ~mask);
    }

    public boolean isActive(int round) {
        if (round < 1 || round > 30) {
            return false;
        }
        long mask = 1L << round;
        return (this.data & mask) != 0;
    }

    public static WeeklyStatus create() {
        return new WeeklyStatus();
    }

    public Map<Integer, Boolean> getStatusAsMap(List<Integer> allRounds) {
        Map<Integer, Boolean> statusMap = new HashMap<>();
        for (Integer round : allRounds) {
            statusMap.put(round, this.isActive(round));
        }
        return statusMap;
    }
}
