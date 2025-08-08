package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Todo: 엔티티 삭제
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyAnnouncement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "study_announcement_id")
    private Long id;

    private String title;

    @Column(length = 3000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lecture_id")
    private Lecture lecture;

    @Builder
    public StudyAnnouncement(String title, String content, Study study) {
        this.title = title;
        this.content = content;
        this.study = study;
    }
}
