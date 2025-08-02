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
public class Assignment {

    // Todo: Int로 비트마스킹
    // VARBINARY(255)
    private byte[] rawAssignmentData;

    @ElementCollection
    @CollectionTable(name = "assignment_status", joinColumns = @JoinColumn(name = "study_member_id"))
    @MapKeyColumn(name = "assignment_key")
    @Column(name = "is_completed")
    private Map<Integer, Boolean> status = new HashMap<>();

    public int getCompletedCount() {
        return (int) status.values().stream().filter(Boolean::booleanValue).count();
    }
}
