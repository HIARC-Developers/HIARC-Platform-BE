package com.hiarc.hiarc.domain.study.domain.vo;

import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class Attendance {

    private byte[] rawAttendanceData;

    public void updateStatus(Integer week, Boolean status) {
        this.status.put(week, status);
    }

    public int getPresentCount() {
        return (int) status.values().stream().filter(Boolean::booleanValue).count();
    }
}
