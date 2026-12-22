package com.hiarc.hiarc.domain.common;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * {@code registerEvent(...)} 로 등록한 이벤트는 명시적 {@code repository.save()} 시점에만 발행(dirty checking 만으로는 미발행).
 * 전환 전 작성자가 필요한 엔티티는 구 감사 컬럼({@code created_member_id} 등)을 읽기 전용으로 별도 매핑
 */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity extends AbstractAggregateRoot<BaseEntity> {

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime lastModifiedAt;

    @CreatedBy
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_member_v3_id", updatable = false)
    private MemberV3 createdBy;

    @LastModifiedBy
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modified_member_v3_id")
    private MemberV3 lastModifiedBy;
}
