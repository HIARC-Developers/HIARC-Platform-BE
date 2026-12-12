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
 * 감사 필드 + 도메인 이벤트 발행 버퍼({@link AbstractAggregateRoot})를 제공하는 공통 상위 클래스.
 *
 * <p>이벤트 버퍼는 transient라 스키마에 영향이 없다. {@code registerEvent(...)}로 등록한 이벤트는 명시적
 * {@code repository.save()} 시점에 발행된다 — dirty checking만으로는 발행되지 않는다.
 *
 * <p>감사자는 {@link MemberV3} 다(#196). 컬럼은 V17·V20 이 만든 {@code created_member_v3_id}·{@code modified_member_v3_id} 이고, 구
 * {@code created_member_id}·{@code modified_member_id} 는 DB 에 남아 지난 기록을 담는다. 전환 전 작성자를 보여 줘야 하는 엔티티는 구 컬럼을
 * 읽기 전용으로 따로 매핑한다(예: {@code Announcement.legacyCreatedBy}).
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
