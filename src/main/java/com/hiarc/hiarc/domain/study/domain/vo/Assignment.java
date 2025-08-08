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
public class Assignment {

    @Column(name = "assignment_data")
    private long data = 0L;

    private Assignment(long data) {
        this.data = data;
    }

    public int getCompletedCount() {
        return Long.bitCount(this.data);
    }

    public Assignment updateStatus(int week, boolean isCompleted) {
        if (week < 1 || week > 15) {
            throw new GeneralException(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        long mask = 1L << (week - 1);
        long newData;

        if (isCompleted) {
            newData = this.data | mask;
        } else {
            newData = this.data & ~mask;
        }

        return new Assignment(newData);
    }

    public boolean isCompleted(int week) {
        if (week < 1 || week > 15) {
            return false;
        }
        long mask = 1L << (week - 1);
        return (this.data & mask) != 0;
    }

    public List<Boolean> getStatusAsList(int totalWeeks) {
        List<Boolean> statusList = new ArrayList<>();
        for (int i = 1; i <= totalWeeks; i++) {
            statusList.add(isCompleted(i));
        }
        return statusList;
    }

    public static Assignment create() {
        return new Assignment();
    }
}
