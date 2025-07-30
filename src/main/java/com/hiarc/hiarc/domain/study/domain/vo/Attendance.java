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

    // VARBINARY(255)
    private byte[] rawAttendanceData;
}
