package com.hiarc.hiarc.domain.announcement.domain;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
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

    @ManyToOne(fetch = FetchType.LAZY)
    private Member author;

    public void update(String title, String description, AnnouncementType type, Boolean isPublic) {
        if (title != null) this.title = title;
        if (description != null) this.description = description;
        if (type != null) this.announcementType = type;
        if (isPublic != null) this.isPublic = isPublic;
    }
}
