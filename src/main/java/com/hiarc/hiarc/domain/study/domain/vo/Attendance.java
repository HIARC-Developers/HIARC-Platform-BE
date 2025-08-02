package com.hiarc.hiarc.domain.study.domain.vo;

import jakarta.persistence.*;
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

    // Todo: Int로 비트마스킹 (32자리 표현)
    // VARBINARY(255)
    private byte[] rawAttendanceData;

    @ElementCollection
    @CollectionTable(name = "attendance_status", joinColumns = @JoinColumn(name = "study_member_id"))
    @MapKeyColumn(name = "week_number")
    @Column(name = "is_present")
    private Map<Integer, Boolean> status = new HashMap<>();

    public Attendance updateStatus(Integer week, Boolean newStatus) {
        Map<Integer, Boolean> newMap = new HashMap<>(this.status);
        newMap.put(week, newStatus);
        return new Attendance(this.rawAttendanceData, newMap);
    }

    public int getPresentCount() {
        return (int) status.values().stream().filter(Boolean::booleanValue).count();
    }
}
