package com.hiarc.hiarc.domain.study.domain.vo;

import jakarta.persistence.Embeddable;
import java.util.HashMap;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class Attendance {

    private byte[] rawAttendanceData;
    private Map<Integer, Boolean> status = new HashMap<>();

    public void updateStatus(Integer week, Boolean status) {
        this.status.put(week, status);
    }

    public int getPresentCount() {
        return (int) status.values().stream().filter(Boolean::booleanValue).count();
    }
}
