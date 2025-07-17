package com.hiarc.hiarc.domain.announcement.domain;

import com.hiarc.hiarc.domain.semester.domain.Semester;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "announcement_id")
    private Long id;

    private String title;

    private String description;

    private String applicationUrl;

    private String attachedUrl;

    @Enumerated(EnumType.STRING)
    private AnnouncementType announcementType;

    private Boolean isPublic;

    @ManyToOne(fetch = FetchType.LAZY)
    private Semester semester;
}
