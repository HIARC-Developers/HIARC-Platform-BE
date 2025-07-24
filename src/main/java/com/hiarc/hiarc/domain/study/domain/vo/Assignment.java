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
public class Assignment {

    private byte[] rawAssignmentData;
    private Map<Integer, Boolean> status = new HashMap<>();

    public int getCompletedCount() {
        return (int) status.values().stream().filter(Boolean::booleanValue).count();
    }
}
