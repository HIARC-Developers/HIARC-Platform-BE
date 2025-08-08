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
public class Attendance {

    @Column(name = "attendance_data")
    private long data = 0L;

    private Attendance(long data) {
        this.data = data;
    }

    public int getPresentCount() {
        return Long.bitCount(this.data);
    }

    public Attendance updateStatus(int week, boolean isPresent) {
        if (week < 1 || week > 15) {
            throw new GeneralException(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        long mask = 1L << (week - 1);
        long newData;

        if (isPresent) {
            newData = this.data | mask;
        } else {
            newData = this.data & ~mask;
        }

        return new Attendance(newData);
    }

    public boolean isPresent(int week) {
        if (week < 1 || week > 15) {
            return false;
        }
        long mask = 1L << (week - 1);

        return (this.data & mask) != 0;
    }

    public List<Boolean> getStatusAsList(int totalWeeks) {
        List<Boolean> statusList = new ArrayList<>();
        for (int i = 1; i <= totalWeeks; i++) {
            statusList.add(isPresent(i));
        }
        return statusList;
    }

    public static Attendance create() {
        return new Attendance();
    }
}
